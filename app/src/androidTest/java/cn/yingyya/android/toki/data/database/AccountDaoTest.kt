/**
 * 验证账号数据库访问接口的增删改查、排序与分页行为。
 */
package cn.yingyya.android.toki.data.database

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AccountDaoTest {
    private lateinit var database: TokiDatabase
    private lateinit var dao: AccountDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, TokiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.accountDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `queries sort by sort order then creation time`() = runBlocking {
        dao.insert(entity(id = "a", sortOrder = 0, createdAt = 10))
        dao.insert(entity(id = "b", sortOrder = 0, createdAt = 5))
        dao.insert(entity(id = "c", sortOrder = 1, createdAt = 20))
        dao.insert(entity(id = "d", sortOrder = 1, createdAt = 15))

        val expectedIds = listOf("b", "a", "d", "c")

        assertEquals(expectedIds, dao.getAll().map(AccountEntity::id))
        assertEquals(
            expectedIds,
            dao.observeAll().first().map(AccountEntity::id),
        )
    }

    @Test
    fun `find by fingerprint returns matching entity or null`() = runBlocking {
        dao.insert(entity(id = "a", fingerprint = "fingerprint-a"))

        val found = dao.findByFingerprint("fingerprint-a")

        assertEquals("a", found?.id)
        assertNull(dao.findByFingerprint("missing"))
    }

    @Test
    fun `max sort order returns minus one for empty table and highest value otherwise`() =
        runBlocking {
            assertEquals(-1, dao.maxSortOrder())

            dao.insert(entity(id = "a", sortOrder = 7))
            dao.insert(entity(id = "b", sortOrder = 2))

            assertEquals(7, dao.maxSortOrder())
        }

    @Test
    fun `paged query uses the same stable ordering as full queries`() = runBlocking {
        dao.insert(entity(id = "d", sortOrder = 1, createdAt = 15))
        dao.insert(entity(id = "b", sortOrder = 0, createdAt = 5))
        dao.insert(entity(id = "a", sortOrder = 0, createdAt = 10))
        dao.insert(entity(id = "c", sortOrder = 1, createdAt = 20))

        val firstPage = dao.getPage(limit = 2, offset = 0)
        val secondPage = dao.getPage(limit = 2, offset = 2)

        assertEquals(listOf("b", "a"), firstPage.map(AccountEntity::id))
        assertEquals(listOf("d", "c"), secondPage.map(AccountEntity::id))
        assertEquals(dao.getAll(), firstPage + secondPage)
    }

    @Test
    fun `upsert inserts and replaces an existing row`() = runBlocking {
        val initial = entity(id = "a")
        dao.upsert(initial)

        val replacement = initial.copy(
            issuer = "Replacement",
            secretCipher = byteArrayOf(9, 8, 7),
        )
        dao.upsert(replacement)

        val stored = dao.getAll().single()
        assertEquals("Replacement", stored.issuer)
        assertArrayEquals(byteArrayOf(9, 8, 7), stored.secretCipher)
    }

    @Test
    fun `update reports affected rows and updates every field`() = runBlocking {
        val initial = entity(id = "a")
        dao.insert(initial)

        val replacement = initial.copy(
            issuer = "Updated",
            accountName = "updated-account",
            digits = 8,
            period = 60,
            sortOrder = 4,
        )

        assertEquals(1, dao.update(replacement))
        assertEquals(replacement, dao.getAll().single())
        assertEquals(0, dao.update(entity(id = "missing")))
    }

    @Test
    fun `duplicate primary key insertion is rejected`() = runBlocking {
        dao.insert(entity(id = "a"))

        assertThrows(SQLiteConstraintException::class.java) {
            runBlocking {
                dao.insert(entity(id = "a", fingerprint = "another"))
            }
        }
        assertEquals(1, dao.getAll().size)
    }

    @Test
    fun `update sort order reports whether a row exists`() = runBlocking {
        dao.insert(entity(id = "a", sortOrder = 0))

        assertEquals(1, dao.updateSortOrder("a", 5))
        assertEquals(5, dao.getAll().single().sortOrder)
        assertEquals(0, dao.updateSortOrder("missing", 5))
    }

    @Test
    fun `delete by id removes one row and delete all removes remaining rows`() =
        runBlocking {
            dao.insert(entity(id = "a"))
            dao.insert(entity(id = "b"))
            dao.insert(entity(id = "c"))

            assertEquals(1, dao.deleteById("b"))
            assertEquals(listOf("a", "c"), dao.getAll().map(AccountEntity::id))
            assertEquals(0, dao.deleteById("missing"))
            assertEquals(2, dao.deleteAll())
            assertEquals(emptyList<String>(), dao.getAll().map(AccountEntity::id))
        }

    private fun entity(
        id: String,
        fingerprint: String = "fingerprint-$id",
        sortOrder: Int = 0,
        createdAt: Long = 1_000L,
    ): AccountEntity =
        AccountEntity(
            id = id,
            issuer = "Issuer",
            accountName = "Account $id",
            fingerprint = fingerprint,
            secretCipher = byteArrayOf(1, 2, 3),
            secretIv = byteArrayOf(4, 5, 6),
            algorithm = "HmacSHA1",
            digits = 6,
            period = 30,
            createdAt = createdAt,
            updatedAt = createdAt,
            sortOrder = sortOrder,
        )
}
