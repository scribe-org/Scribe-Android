package be.scri.helpers.data

import DataContract
import DeclensionNode
import Declensions
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DeclensionDataManagerTest {
    private lateinit var manager: DeclensionDataManager

    @Before
    fun setUp() {
        manager = DeclensionDataManager()
    }

    @Test
    fun getDeclensionsReturnsCorrectDeclensions() {
        val mockYamlData = mockk<DataContract>(relaxed = true)
        val mockDeclensionNode1 = DeclensionNode(value = "value1", declensionForms = null)
        val mockDeclensionNode2 = DeclensionNode(value = "value2", declensionForms = null)
        val mockDeclensionForms = mapOf(1 to mockDeclensionNode1, 2 to mockDeclensionNode2)
        val mockDeclensionData = Declensions(title = "Test Title", sectionTitle = null, declensionForms = mockDeclensionForms)
        val mockDeclensionsMap = mapOf(1 to mockDeclensionData)

        // Mock the declensions property of DataContract
        every { mockYamlData.declensions } returns mockDeclensionsMap

        val result = manager.getDeclensions("en", mockYamlData)

        assertNotNull(result)
        assertTrue(result.containsKey("Test Title"))
        assertEquals(2, result["Test Title"]?.size)
    }

    @Test
    fun getDeclensionsReturnsEmptyMapWhenYamlDataIsNull() {
        val result = manager.getDeclensions("en", null)

        assertNotNull(result)
        assertTrue(result.isEmpty())
    }

    @Test
    fun getDeclensionsFiltersOutEntriesWithNullTitleAndForms() {
        val mockYamlData = mockk<DataContract>(relaxed = true)
        val invalidDeclensionData = Declensions(title = null, sectionTitle = null, declensionForms = null)
        val mockDeclensionsMap = mapOf(1 to invalidDeclensionData)

        every { mockYamlData.declensions } returns mockDeclensionsMap

        val result = manager.getDeclensions("en", mockYamlData)

        assertNotNull(result)
        assertTrue(result.isEmpty())
    }

    @Test
    fun getDeclensionsUsesSectionTitleWhenTitleIsNull() {
        val mockYamlData = mockk<DataContract>(relaxed = true)
        val mockDeclensionNode = DeclensionNode(value = "value1", declensionForms = null)
        val mockDeclensionForms = mapOf(1 to mockDeclensionNode)
        val mockDeclensionData = Declensions(title = null, sectionTitle = "Section Title", declensionForms = mockDeclensionForms)
        val mockDeclensionsMap = mapOf(1 to mockDeclensionData)

        every { mockYamlData.declensions } returns mockDeclensionsMap

        val result = manager.getDeclensions("en", mockYamlData)

        assertNotNull(result)
        assertTrue(result.containsKey("Section Title"))
        assertEquals(1, result["Section Title"]?.size)
    }

    @Test
    fun getDeclensionsReturnsEmptyMapWhenDeclensionsYamlIsEmpty() {
        val mockYamlData = mockk<DataContract>(relaxed = true)
        every { mockYamlData.declensions } returns emptyMap()

        val result = manager.getDeclensions("en", mockYamlData)

        assertNotNull(result)
        assertTrue(result.isEmpty())
    }

    @Test
    fun getDeclensionsSortsKeysAndParsesNestedForms() {
        val mockYamlData = mockk<DataContract>(relaxed = true)
        val subNode = DeclensionNode(value = "subValue", declensionForms = null)
        val validNode = DeclensionNode(value = "value", declensionForms = null)
        val invalidNode = DeclensionNode(value = null, declensionForms = null)

        val mockDeclensionForms =
            mapOf(
                3 to validNode,
                1 to invalidNode, // Should be filtered out
                2 to DeclensionNode(value = null, declensionForms = mapOf(1 to subNode)),
            )

        val declension1 = Declensions(title = "Title B", sectionTitle = null, declensionForms = mockDeclensionForms)
        val declension2 = Declensions(title = "Title A", sectionTitle = null, declensionForms = mockDeclensionForms)

        val mockDeclensionsMap =
            mapOf(
                2 to declension1,
                1 to declension2,
            )

        every { mockYamlData.declensions } returns mockDeclensionsMap

        val result = manager.getDeclensions("en", mockYamlData)

        assertNotNull(result)
        val keys = result.keys.toList()
        assertEquals(listOf("Title A", "Title B"), keys)

        val forms = result["Title A"]
        assertNotNull(forms)
        assertEquals(2, forms?.size)
    }
}
