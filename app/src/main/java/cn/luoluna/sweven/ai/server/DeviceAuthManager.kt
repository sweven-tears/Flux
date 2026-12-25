package cn.luoluna.sweven.ai.server

import android.content.Context
import cn.luoluna.sweven.ai.data.db.AuthDeviceDao
import cn.luoluna.sweven.ai.data.db.AuthDeviceEntity
import cn.luoluna.sweven.ai.data.db.AppDatabase

sealed interface AuthDecision {
    /** 放行并携带设备实体（含响应模式等设备级配置） */
    data class Allowed(val device: AuthDeviceEntity) : AuthDecision
    data class NeedsApproval(val isNew: Boolean) : AuthDecision
    data object RateLimited : AuthDecision
    data object Blocked : AuthDecision
}

/**
 * 局域网设备鉴权：未知设备申请需在手机上批准；撤销与拉黑状态由设备管理控制。
 */
class DeviceAuthManager(
    private val dao: AuthDeviceDao,
    private val failureLimiter: AuthFailureLimiter = AuthFailureLimiter(),
    private val pendingNotifier: (deviceId: String, ip: String) -> Unit = { _, _ -> },
) {
    /** Android wiring constructor; the primary constructor stays usable from plain JVM tests. */
    constructor(context: Context, dao: AuthDeviceDao) : this(
        dao = dao,
        pendingNotifier = { deviceId, ip -> Notifications.notifyPendingDevice(context, deviceId, ip) },
    )

    suspend fun check(deviceId: String, ip: String): AuthDecision {
        val now = System.currentTimeMillis()
        if (failureLimiter.isLimited(ip, now)) return AuthDecision.RateLimited
        repeat(4) {
            val existing = dao.byId(deviceId)
            if (existing == null) {
                val createdAt = System.currentTimeMillis()
                val inserted = dao.insertIfAbsent(
                    AuthDeviceEntity(
                        deviceId = deviceId,
                        lastIp = ip,
                        status = AuthDeviceEntity.STATUS_PENDING,
                        requestCount = 1,
                        firstSeenAt = createdAt,
                        lastSeenAt = createdAt,
                    )
                )
                if (inserted != -1L) {
                    pendingNotifier(deviceId, ip)
                    return failed(ip, AuthDecision.NeedsApproval(isNew = true))
                }
                return@repeat
            }
            when (existing.status) {
                AuthDeviceEntity.STATUS_AUTHORIZED -> {
                    val updatedAt = System.currentTimeMillis()
                    if (dao.bumpIfStatus(deviceId, AuthDeviceEntity.STATUS_AUTHORIZED, ip, updatedAt) > 0) {
                        return AuthDecision.Allowed(existing.copy(requestCount = existing.requestCount + 1, lastSeenAt = updatedAt, lastIp = ip))
                    }
                    return@repeat
                }
                AuthDeviceEntity.STATUS_BLOCKED -> {
                    dao.bumpIfStatus(deviceId, AuthDeviceEntity.STATUS_BLOCKED, ip, System.currentTimeMillis())
                    return AuthDecision.Blocked
                }
                else -> {
                    dao.bumpIfStatus(deviceId, AuthDeviceEntity.STATUS_PENDING, ip, System.currentTimeMillis())
                    return failed(ip, AuthDecision.NeedsApproval(isNew = false))
                }
            }
        }
        val current = dao.byId(deviceId)
        if (current?.status == AuthDeviceEntity.STATUS_AUTHORIZED) {
            val updatedAt = System.currentTimeMillis()
            if (dao.bumpIfStatus(deviceId, AuthDeviceEntity.STATUS_AUTHORIZED, ip, updatedAt) > 0) {
                return AuthDecision.Allowed(current.copy(requestCount = current.requestCount + 1, lastSeenAt = updatedAt, lastIp = ip))
            }
        }
        return failed(ip, AuthDecision.NeedsApproval(isNew = false))
    }

    private fun failed(ip: String, decision: AuthDecision): AuthDecision =
        if (failureLimiter.recordFailure(ip, System.currentTimeMillis())) AuthDecision.RateLimited else decision

    /** Approve only the row still awaiting phone approval. */
    suspend fun approve(deviceId: String): Boolean =
        dao.approvePending(deviceId, System.currentTimeMillis()) > 0

    companion object {
        const val HEADER_DEVICE_ID = "X-Device-Id"

        fun fromDatabase(context: Context, db: AppDatabase): DeviceAuthManager =
            DeviceAuthManager(context.applicationContext, db.authDeviceDao())
    }
}

/** Bounded per-IP rolling-window failure limiter; safe for concurrent server requests. */
class AuthFailureLimiter(
    private val maxFailures: Int = 10,
    private val windowMs: Long = 60_000L,
    private val maxTrackedIps: Int = 4096,
) {
    private val failures = LinkedHashMap<String, java.util.ArrayDeque<Long>>(16, 0.75f, true)

    @Synchronized
    fun recordFailure(ip: String, now: Long): Boolean {
        val times = failures.getOrPut(ip) { java.util.ArrayDeque() }
        prune(times, now)
        times.addLast(now)
        while (failures.size > maxTrackedIps) {
            val iterator = failures.entries.iterator()
            if (!iterator.hasNext()) break
            iterator.next()
            iterator.remove()
        }
        return times.size >= maxFailures
    }

    @Synchronized
    fun isLimited(ip: String, now: Long): Boolean {
        val times = failures[ip] ?: return false
        prune(times, now)
        if (times.isEmpty()) failures.remove(ip)
        return times.size >= maxFailures
    }

    private fun prune(times: java.util.ArrayDeque<Long>, now: Long) {
        while (times.isNotEmpty() && now - times.first() >= windowMs) times.removeFirst()
    }
}
