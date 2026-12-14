package com.esqueceu.app

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException

class SyncRepository(initial: SyncDoc, private val persist: (SyncDoc) -> Boolean) {
    private val lock = Any()
    private var doc: SyncDoc = initial.also { validateSyncDoc(it) }
    private val flow = MutableStateFlow(doc.shoppingData())

    val state: StateFlow<ShoppingData> = flow.asStateFlow()

    fun snapshot(): SyncDoc = synchronized(lock) { doc }

    fun migrateStorage(migrate: (SyncDoc) -> SyncDoc?): Boolean = synchronized(lock) {
        val stored = migrate(doc) ?: return@synchronized false
        validateSyncDoc(stored)
        doc = stored
        flow.value = stored.shoppingData()
        true
    }

    fun edit(base: ShoppingData, next: ShoppingData): Boolean = synchronized(lock) {
        val updated = try {
            editSync(doc, base, next)
        } catch (e: IllegalArgumentException) {
            return@synchronized false
        }
        if (updated === doc) return@synchronized true
        if (!persist(updated)) return@synchronized false
        doc = updated
        flow.value = updated.shoppingData()
        true
    }

    fun merge(remote: SyncDoc): SyncDoc = synchronized(lock) {
        val merged = mergeSync(doc, remote)
        if (merged != doc) {
            if (!persist(merged)) throw IOException("Falha ao gravar dados de sync")
            doc = merged
            flow.value = merged.shoppingData()
        }
        doc
    }
}
