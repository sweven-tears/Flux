package cn.luoluna.sweven.ai.server

import cn.luoluna.sweven.ai.data.db.AuthDeviceDao
import cn.luoluna.sweven.ai.data.db.AuthDeviceEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceAuthManagerTest {
    @Test fun authorizedDeviceNeedsOnlyPhoneApproval() = runBlocking {
        val dao = MemoryAuthDao(authorized())
        val manager = DeviceAuthManager(dao)
        val allowed = manager.check("phone", "10.0.0.2") as AuthDecision.Allowed
        assertEquals("phone", allowed.device.deviceId)
        assertEquals(11, dao.row!!.requestCount)
        assertEquals("10.0.0.2", dao.row!!.lastIp)
    }

    @Test fun revokeRaceCannotAllowRequestAfterConditionalCounterUpdateFails() = runBlocking {
        val dao = MemoryAuthDao(authorized())
        dao.beforeAuthorizedBump = { row -> dao.row = row.copy(status = AuthDeviceEntity.STATUS_BLOCKED) }
        val manager = DeviceAuthManager(dao)

        assertEquals(AuthDecision.Blocked, manager.check("phone", "10.0.0.4"))
        assertFalse(dao.row!!.status == AuthDeviceEntity.STATUS_AUTHORIZED)
    }

    @Test fun approvalOnlyUpdatesPendingWithoutCreatingASecret() = runBlocking {
        val dao = MemoryAuthDao(AuthDeviceEntity(deviceId = "phone", lastIp = "10.0.0.5", status = AuthDeviceEntity.STATUS_PENDING))
        val manager = DeviceAuthManager(dao)

        assertTrue(manager.approve("phone"))
        assertEquals("", dao.row!!.tokenHash)
        assertEquals(AuthDeviceEntity.STATUS_AUTHORIZED, dao.row!!.status)
        assertFalse(manager.approve("phone"))
    }

    private fun authorized() =
        AuthDeviceEntity(
            deviceId = "phone",
            lastIp = "10.0.0.1",
            status = AuthDeviceEntity.STATUS_AUTHORIZED,
            requestCount = 10,
            authorizedAt = 1L,
        )

    private class MemoryAuthDao(initial: AuthDeviceEntity? = null) : AuthDeviceDao {
        var row: AuthDeviceEntity? = initial
        var beforeAuthorizedBump: ((AuthDeviceEntity) -> Unit)? = null

        override fun observeAll(): Flow<List<AuthDeviceEntity>> = flowOf(listOfNotNull(row))
        override suspend fun all(): List<AuthDeviceEntity> = listOfNotNull(row)
        override fun observeByStatus(status: String): Flow<List<AuthDeviceEntity>> = flowOf(listOfNotNull(row?.takeIf { it.status == status }))
        override suspend fun byId(deviceId: String): AuthDeviceEntity? = row?.takeIf { it.deviceId == deviceId }
        override suspend fun upsert(d: AuthDeviceEntity) { row = d }
        override suspend fun insertIfAbsent(d: AuthDeviceEntity): Long {
            if (row != null) return -1L
            row = d
            return 1L
        }
        override suspend fun bumpIfStatus(deviceId: String, status: String, ip: String, now: Long): Int {
            val current = row?.takeIf { it.deviceId == deviceId && it.status == status } ?: return 0
            if (status == AuthDeviceEntity.STATUS_AUTHORIZED) beforeAuthorizedBump?.invoke(current)
            val latest = row?.takeIf { it.deviceId == deviceId && it.status == status } ?: return 0
            row = latest.copy(requestCount = latest.requestCount + 1, lastSeenAt = now, lastIp = ip)
            return 1
        }
        override suspend fun approvePending(deviceId: String, now: Long): Int {
            val current = row?.takeIf { it.deviceId == deviceId && it.status == AuthDeviceEntity.STATUS_PENDING } ?: return 0
            row = current.copy(status = AuthDeviceEntity.STATUS_AUTHORIZED, tokenHash = "", authorizedAt = now)
            return 1
        }
        override suspend fun upsertAll(list: List<AuthDeviceEntity>) { list.forEach { row = it } }
        override suspend fun clearAll() { row = null }
        override suspend fun setLabel(deviceId: String, label: String?) { row = row?.copy(label = label) }
        override suspend fun setResponseMode(deviceId: String, mode: String) { row = row?.copy(responseMode = mode) }
        override suspend fun delete(deviceId: String) { if (row?.deviceId == deviceId) row = null }
    }
}
