package com.esqueceu.app

import android.content.Context

class ShoppingStore(context: Context) {
    private val preferences = context.getSharedPreferences("shopping", Context.MODE_PRIVATE)

    fun load(): ShoppingData {
        // An absent key means first launch. Saved empty lists must stay empty.
        val saved = preferences.getString("data", null) ?: return sampleData()
        return decodeShoppingData(saved)
    }

    fun save(data: ShoppingData): Boolean =
        preferences.edit().putString("data", encodeShoppingData(data)).commit()
}
