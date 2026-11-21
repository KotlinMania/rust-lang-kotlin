// rust-kotlin: manual
package io.github.kotlinmania.rustlang.std.sys.time

import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.time.Duration
import io.github.kotlinmania.rustlang.std.sys.os.stdOsMonotonicNow
import io.github.kotlinmania.rustlang.std.sys.os.stdOsRealtimeNow

private const val NSEC_PER_SEC: Int = 1_000_000_000

private fun compareTimespec(
    aSec: Long,
    aNsec: Int,
    bSec: Long,
    bNsec: Int,
): Int {
    val secCmp = aSec.compareTo(bSec)
    return if (secCmp != 0) secCmp else aNsec.compareTo(bNsec)
}

private fun subTimespecNonNegative(
    aSec: Long,
    aNsec: Int,
    bSec: Long,
    bNsec: Int,
): Duration {
    var diffSec = aSec.toULong() - bSec.toULong()
    var diffNsec = aNsec - bNsec
    if (diffNsec < 0) {
        diffSec -= 1uL
        diffNsec += NSEC_PER_SEC
    }
    return Duration.new(diffSec, diffNsec.toUInt())
}

private fun checkedAddTimespec(
    tvSec: Long,
    tvNsec: Int,
    dur: Duration,
): Pair<Long, Int>? {
    var newNsec = tvNsec + dur.subsecNanos().toInt()
    var carry = 0uL
    if (newNsec >= NSEC_PER_SEC) {
        newNsec -= NSEC_PER_SEC
        carry = 1uL
    }
    val secs = dur.asSecs()
    if (secs == ULong.MAX_VALUE && carry > 0uL) {
        return null
    }
    val totalAdd = secs + carry
    val maxDist = Long.MAX_VALUE.toULong() - tvSec.toULong()
    if (totalAdd > maxDist) {
        return null
    }
    return Pair((tvSec.toULong() + totalAdd).toLong(), newNsec)
}

private fun checkedSubTimespec(
    tvSec: Long,
    tvNsec: Int,
    dur: Duration,
): Pair<Long, Int>? {
    var newNsec = tvNsec - dur.subsecNanos().toInt()
    var borrow = 0uL
    if (newNsec < 0) {
        newNsec += NSEC_PER_SEC
        borrow = 1uL
    }
    val secs = dur.asSecs()
    if (secs == ULong.MAX_VALUE && borrow > 0uL) {
        return null
    }
    val totalSub = secs + borrow
    val maxDist = tvSec.toULong() - Long.MIN_VALUE.toULong()
    if (totalSub > maxDist) {
        return null
    }
    return Pair((tvSec.toULong() - totalSub).toLong(), newNsec)
}

public open class Instant(
    public val tvSec: Long,
    public val tvNsec: Int,
) : Comparable<Instant> {
    public open fun checkedSubInstant(other: Instant): Duration? =
        if (compareTimespec(tvSec, tvNsec, other.tvSec, other.tvNsec) >= 0) {
            subTimespecNonNegative(tvSec, tvNsec, other.tvSec, other.tvNsec)
        } else {
            null
        }

    public open fun checkedAddDuration(other: Duration): Instant? =
        checkedAddTimespec(tvSec, tvNsec, other)?.let { Instant(it.first, it.second) }

    public open fun checkedSubDuration(other: Duration): Instant? =
        checkedSubTimespec(tvSec, tvNsec, other)?.let { Instant(it.first, it.second) }

    public open fun fmt(f: StringBuilder): Result<Unit, Unit> {
        f.append("Instant { tv_sec: $tvSec, tv_nsec: $tvNsec }")
        return Result.Ok(Unit)
    }

    override fun compareTo(other: Instant): Int = compareTimespec(tvSec, tvNsec, other.tvSec, other.tvNsec)

    override fun equals(other: Any?): Boolean =
        other is Instant && tvSec == other.tvSec && tvNsec == other.tvNsec

    override fun hashCode(): Int = 31 * tvSec.hashCode() + tvNsec

    override fun toString(): String = "Instant(tvSec=$tvSec, tvNsec=$tvNsec)"

    public companion object {
        public fun now(): Instant {
            val ts = stdOsMonotonicNow()
            return Instant(ts.secs, ts.nsecs)
        }
    }
}

public open class SystemTime(
    public val tvSec: Long,
    public val tvNsec: Int,
) : Comparable<SystemTime> {
    public open fun subTime(other: SystemTime): Result<Duration, Duration> =
        if (compareTimespec(tvSec, tvNsec, other.tvSec, other.tvNsec) >= 0) {
            Result.Ok(subTimespecNonNegative(tvSec, tvNsec, other.tvSec, other.tvNsec))
        } else {
            Result.Err(subTimespecNonNegative(other.tvSec, other.tvNsec, tvSec, tvNsec))
        }

    public open fun checkedAddDuration(other: Duration): SystemTime? =
        checkedAddTimespec(tvSec, tvNsec, other)?.let { SystemTime(it.first, it.second) }

    public open fun checkedSubDuration(other: Duration): SystemTime? =
        checkedSubTimespec(tvSec, tvNsec, other)?.let { SystemTime(it.first, it.second) }

    public open fun fmt(f: StringBuilder): Result<Unit, Unit> {
        f.append("SystemTime { tv_sec: $tvSec, tv_nsec: $tvNsec }")
        return Result.Ok(Unit)
    }

    override fun compareTo(other: SystemTime): Int = compareTimespec(tvSec, tvNsec, other.tvSec, other.tvNsec)

    override fun equals(other: Any?): Boolean =
        other is SystemTime && tvSec == other.tvSec && tvNsec == other.tvNsec

    override fun hashCode(): Int = 31 * tvSec.hashCode() + tvNsec

    override fun toString(): String = "SystemTime(tvSec=$tvSec, tvNsec=$tvNsec)"

    public companion object {
        public val MAX: SystemTime = SystemTime(Long.MAX_VALUE, 999_999_999)
        public val MIN: SystemTime = SystemTime(Long.MIN_VALUE, 0)

        public fun now(): SystemTime {
            val ts = stdOsRealtimeNow()
            return SystemTime(ts.secs, ts.nsecs)
        }
    }
}

public val UNIX_EPOCH: SystemTime = SystemTime(0L, 0)
