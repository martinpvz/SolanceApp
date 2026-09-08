package com.example.solanceapp.data.model

import org.junit.Assert.*
import org.junit.Test

/**
 * Tests unitarios para TransactionCategories.
 */
class TransactionCategoriesTest {

    @Test
    fun `categories contiene todas las categorías esperadas`() {
        // Assert
        assertTrue(TransactionCategories.categories.contains("Comida y Bebidas"))
        assertTrue(TransactionCategories.categories.contains("Supermercado"))
        assertTrue(TransactionCategories.categories.contains("Transporte"))
        assertTrue(TransactionCategories.categories.contains("Entretenimiento"))
        assertTrue(TransactionCategories.categories.contains("General"))
    }

    @Test
    fun `categories tiene al menos 10 categorías`() {
        // Assert
        assertTrue("Debe haber al menos 10 categorías", 
            TransactionCategories.categories.size >= 10)
    }

    @Test
    fun `categories no contiene duplicados`() {
        // Arrange
        val categories = TransactionCategories.categories
        
        // Assert
        assertEquals("No debe haber categorías duplicadas",
            categories.size, categories.toSet().size)
    }

    @Test
    fun `categories no contiene strings vacíos`() {
        // Assert
        TransactionCategories.categories.forEach { category ->
            assertTrue("Categoría no debe estar vacía", category.isNotBlank())
        }
    }

    @Test
    fun `General está incluido como categoría`() {
        // Assert
        assertTrue("General debe estar incluido",
            TransactionCategories.categories.contains("General"))
    }
}
