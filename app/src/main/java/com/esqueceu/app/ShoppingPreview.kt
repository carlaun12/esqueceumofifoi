package com.esqueceu.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview

@Preview(showBackground = true, widthDp = 393, heightDp = 852, name = "Esqueceu · início")
@Composable
private fun ShoppingPreview() {
    EsqueceuTheme { ShoppingApp(sampleData(), persist = { true }) }
}
