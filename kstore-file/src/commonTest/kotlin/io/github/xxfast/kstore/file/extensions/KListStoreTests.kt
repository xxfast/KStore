@file:OptIn(ExperimentalSerializationApi::class)

package io.github.xxfast.kstore.file.extensions

import app.cash.turbine.test
import io.github.xxfast.kstore.DefaultJson
import io.github.xxfast.kstore.KStore
import io.github.xxfast.kstore.extensions.get
import io.github.xxfast.kstore.extensions.getOrEmpty
import io.github.xxfast.kstore.extensions.map
import io.github.xxfast.kstore.extensions.mapIndexed
import io.github.xxfast.kstore.extensions.minus
import io.github.xxfast.kstore.extensions.plus
import io.github.xxfast.kstore.extensions.updatesOrEmpty
import io.github.xxfast.kstore.file.Cat
import io.github.xxfast.kstore.file.MYLO
import io.github.xxfast.kstore.file.OREO
import kotlinx.coroutines.test.runTest
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.io.encodeToSink
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class KListStoreTests {
  private val file: Path = Path("test_lists.json")
  private val store: KStore<List<Cat>> = listStoreOf(file = file)

  @AfterTest
  fun setup() {
    SystemFileSystem.delete(file, mustExist = false)
  }

  @Test
  fun testReadEmpty() = runTest {
    val expect: List<Cat> = emptyList()
    val actual: List<Cat> = store.getOrEmpty()
    assertEquals(expect, actual)
  }

  @Test
  fun testReadIndexFromEmptyList() = runTest {
    assertEquals(null, store.get(0))
  }

  @Test
  fun testReadIndex() = runTest {
    store.plus(OREO, MYLO)
    val expect: Cat = MYLO
    val actual: Cat? = store.get(1)
    assertEquals(expect, actual)
    assertEquals(null, store.get(2))
  }

  @Test
  fun testReadDefault() = runTest {
    val defaultStore: KStore<List<Cat>> = listStoreOf(file = file, default = listOf(MYLO))
    val expect: List<Cat> = listOf(MYLO)
    val actual: List<Cat> = defaultStore.getOrEmpty()
    assertEquals(expect, actual)
  }

  @Test
  fun testReadPreviouslyStoredList() = runTest {
    SystemFileSystem.sink(file).buffered().use { DefaultJson.encodeToSink(listOf(OREO) , it) }
    // Mylo will never be sent 😿 because there is already a stored value
    val newStore: KStore<List<Cat>> = listStoreOf(file = file, default = listOf(MYLO))
    val expect: List<Cat> = listOf(OREO)
    val actual: List<Cat> = newStore.getOrEmpty()
    assertEquals(expect, actual)
  }

  @Test
  fun testPlus() = runTest {
    store.plus(OREO)
    val expect: List<Cat> = listOf(OREO)
    val actual: List<Cat> = store.getOrEmpty()
    assertEquals(expect, actual)
  }

  @Test
  fun testMinus() = runTest {
    store.plus(MYLO)
    store.minus(OREO)
    val expect: List<Cat> = listOf(MYLO)
    val actual: List<Cat> = store.getOrEmpty()
    assertEquals(expect, actual)
  }

  @Test
  fun testMap() = runTest {
    store.plus(OREO)
    store.map { cat -> cat.copy(age = cat.age + 1) }
    val expect: List<Cat> = listOf(OREO.copy(age = OREO.age + 1))
    val actual: List<Cat> = store.getOrEmpty()
    assertEquals(expect, actual)
  }

  @Test
  fun testMapIndexed() = runTest {
    store.plus(MYLO)
    store.plus(OREO)
    store.mapIndexed { index, cat -> cat.copy(age = cat.age + index) }
    val expect: List<Cat> = listOf(MYLO, OREO.copy(age = OREO.age + 1))
    val actual: List<Cat> = store.getOrEmpty()
    assertEquals(expect, actual)
  }

  @Test
  fun testUpdatesOrEmptyAfterDelete() = runTest {
    store.plus(MYLO)
    store.updatesOrEmpty.test {
      assertEquals(listOf(MYLO), awaitItem())
      store.delete()
      assertEquals(emptyList(), awaitItem())
    }
  }

  @Test
  fun testUpdatesOrEmpty() = runTest {
    store.updatesOrEmpty.test {
      assertEquals(mutableListOf(), awaitItem())
      store.plus(MYLO)
      val justMylo: List<Cat> = awaitItem()
      assertEquals(listOf(MYLO), justMylo)
      store.plus(OREO)
      val myloAndOreo: List<Cat> = awaitItem()
      assertEquals(listOf(MYLO, OREO), myloAndOreo)
      store.minus(OREO)
      val justMyloAgain: List<Cat> = awaitItem()
      assertEquals(listOf(MYLO), justMyloAgain)
    }
  }
}
