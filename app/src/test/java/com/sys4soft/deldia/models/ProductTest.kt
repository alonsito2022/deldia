package com.sys4soft.deldia.models

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductTest {
    private fun product(stock: Double) = Product().apply { this.stock = stock }

    @Test
    fun sinPedirNoExcedeAunqueElStockSeaNegativo() = assertFalse(product(-100.0).exceedsStock(0))

    @Test
    fun pedirConStockNegativoExcede() = assertTrue(product(-100.0).exceedsStock(1))

    @Test
    fun pedirHastaElStockNoExcede() {
        assertFalse(product(145.0).exceedsStock(145))
        assertTrue(product(145.0).exceedsStock(146))
    }
}
