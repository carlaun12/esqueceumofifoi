package com.esqueceu.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import android.os.Build
import android.os.Environment
import java.io.File
import java.io.IOException

internal const val EXTERNAL_DATABASE_PATH = "esqueceumofofoi/database.db"

internal fun hasExternalDatabaseAccess(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
    else context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

internal class ExternalDatabaseUnavailable(cause: Exception) :
    IOException("Não foi possível abrir o banco de dados no armazenamento externo.", cause)

internal class ExternalShoppingDatabase(private val databaseFile: () -> File) {
    @Suppress("DEPRECATION")
    constructor(context: Context) : this({
        if (!hasExternalDatabaseAccess(context)) throw IOException("Acesso ao armazenamento externo desativado.")
        File(Environment.getExternalStorageDirectory(), EXTERNAL_DATABASE_PATH)
    })

    fun read(): SyncDoc = read(databaseFile())

    private fun read(file: File): SyncDoc =
        open(file, SQLiteDatabase.OPEN_READONLY).use { db ->
            requireShoppingDatabase(db)
            db.rawQuery("SELECT document FROM shopping_state WHERE id = 1", null).use { cursor ->
                if (!cursor.moveToFirst()) throw IOException("O banco de compras está vazio.")
                decodeSyncDoc(cursor.getString(0))
            }
        }

    fun readOrCreate(initial: SyncDoc): SyncDoc {
        val file = databaseFile()
        if (file.exists()) return read(file)
        val directory = checkNotNull(file.parentFile)
        if (!directory.isDirectory && !directory.mkdirs() && !directory.isDirectory) {
            throw IOException("Pasta do banco externo indisponível.")
        }
        if (!file.createNewFile()) return read(file)
        save(file, initial, initialize = true)
        return initial
    }

    fun write(doc: SyncDoc) = save(databaseFile(), doc)

    private fun save(file: File, doc: SyncDoc, initialize: Boolean = false) {
        open(file, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.beginTransaction()
            try {
                if (initialize) {
                    db.execSQL("CREATE TABLE shopping_state (id INTEGER PRIMARY KEY CHECK (id = 1), document TEXT NOT NULL)")
                    db.execSQL("PRAGMA application_id = $APPLICATION_ID")
                } else {
                    requireShoppingDatabase(db)
                }
                db.execSQL(
                    "INSERT OR REPLACE INTO shopping_state (id, document) VALUES (1, ?)",
                    arrayOf(encodeSyncDoc(doc)),
                )
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }

    // Keep the original file available if SQLite detects corruption.
    private fun open(file: File, flags: Int): SQLiteDatabase =
        SQLiteDatabase.openDatabase(file.path, null, flags) { }

    private fun requireShoppingDatabase(db: SQLiteDatabase) {
        db.rawQuery("PRAGMA application_id", null).use { cursor ->
            if (!cursor.moveToFirst() || cursor.getInt(0) != APPLICATION_ID) {
                throw IOException("O arquivo existente não é um banco do Esqueceu mo fi foi?")
            }
        }
    }

    private companion object {
        const val APPLICATION_ID = 0x45535155
    }
}
