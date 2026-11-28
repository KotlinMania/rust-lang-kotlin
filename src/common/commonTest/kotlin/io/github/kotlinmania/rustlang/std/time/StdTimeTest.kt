// port-lint: tests std/tests/time.rs
package io.github.kotlinmania.rustlang.std.time

import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.time.Duration
import io.github.kotlinmania.rustlang.std.thread.functions.sleep
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun assertAlmostEqInstant(
    a: Instant,
    b: Instant,
) {
    if (a != b) {
        val (hi, lo) = if (a > b) Pair(a, b) else Pair(b, a)
        assertTrue(hi.sub(Duration.fromMicros(1uL)) <= lo, "$a is not almost equal to $b")
    }
}

private fun assertAlmostEqSystemTime(
    a: SystemTime,
    b: SystemTime,
) {
    if (a != b) {
        val (hi, lo) = if (a > b) Pair(a, b) else Pair(b, a)
        assertTrue(hi.sub(Duration.fromMicros(1uL)) <= lo, "$a is not almost equal to $b")
    }
}

private fun assertAlmostEqDuration(
    a: Duration,
    b: Duration,
) {
    if (a != b) {
        val (hi, lo) = if (a > b) Pair(a, b) else Pair(b, a)
        assertTrue(hi - Duration.fromMicros(1uL) <= lo, "$a is not almost equal to $b")
    }
}

class StdTimeTest {
    @Test
    fun instantMonotonic() {
        val a = Instant.now()
        var b = Instant.now()
        assertTrue(b >= a)
        if (b == a) {
            sleep(Duration.fromMillis(1uL))
            b = Instant.now()
        }
        assertTrue(b >= a)
    }

    // Multithreaded instant monotonicity is covered in jvmTest and nativeTest worker suites because JS and Wasm targets are single-threaded.

    @Test
    fun instantElapsed() {
        val a = Instant.now()
        assertTrue(a.elapsed() >= Duration.ZERO)
    }

    @Test
    fun instantMath() {
        val a = Instant.now()
        val b = Instant.now()
        val dur = b.durationSince(a)
        assertAlmostEqInstant(b.sub(dur), a)
        assertAlmostEqInstant(a.add(dur), b)

        val second = Duration.SECOND
        assertAlmostEqInstant(a.sub(second).add(second), a)
        assertAlmostEqInstant(a.checkedSub(second)!!.checkedAdd(second)!!, a)

        var maybeT: Instant? = Instant.now()
        val maxDuration = Duration.fromSecs(ULong.MAX_VALUE)
        repeat(2) {
            maybeT = maybeT?.checkedAdd(maxDuration)
        }
        assertNull(maybeT)

        val year = Duration.fromSecs(60uL * 60uL * 24uL * 365uL)
        assertEquals(a.add(year), a.checkedAdd(year))
    }

    @Test
    fun instantMathIsAssociative() {
        val now = Instant.now()
        val offset = Duration.fromMillis(5uL)
        assertEquals(now.add(offset) - now, (now - now) + offset)

        val base = Instant.now()
        val providedOffset = Duration.fromNanos(1uL)
        val later = base.add(providedOffset)
        val measuredOffset = later - base
        assertEquals(providedOffset, measuredOffset)
    }

    @Test
    fun instantDurationSinceSaturates() {
        val a = Instant.now()
        assertEquals(Duration.ZERO, a.sub(Duration.fromDays(1uL)).durationSince(a))
    }

    @Test
    fun instantCheckedDurationSinceNopanic() {
        val now = Instant.now()
        val earlier = now.sub(Duration.SECOND)
        val later = now.add(Duration.SECOND)
        assertNull(earlier.checkedDurationSince(now))
        assertEquals(Duration.SECOND, later.checkedDurationSince(now))
        assertEquals(Duration.ZERO, now.checkedDurationSince(now))
    }

    @Test
    fun instantSaturatingDurationSinceNopanic() {
        val a = Instant.now()
        val ret = a.sub(Duration.SECOND).saturatingDurationSince(a)
        assertEquals(Duration.ZERO, ret)
    }

    @Test
    fun systemTimeMath() {
        val a = SystemTime.now()
        val b = SystemTime.now()
        when (val diff = b.durationSince(a)) {
            is Result.Ok -> {
                val dur = diff.value
                if (dur == Duration.ZERO) {
                    assertAlmostEqSystemTime(a, b)
                } else {
                    assertTrue(b > a)
                    assertAlmostEqSystemTime(b.sub(dur), a)
                    assertAlmostEqSystemTime(a.add(dur), b)
                }
            }
            is Result.Err -> {
                val dur = diff.value.duration()
                assertTrue(a > b)
                assertAlmostEqSystemTime(b.add(dur), a)
                assertAlmostEqSystemTime(a.sub(dur), b)
            }
        }

        val second = Duration.SECOND
        assertAlmostEqDuration(a.durationSince(a.sub(second)).unwrap(), second)
        assertAlmostEqDuration(a.durationSince(a.add(second)).unwrapErr().duration(), second)

        assertAlmostEqSystemTime(a.sub(second).add(second), a)
        assertAlmostEqSystemTime(a.checkedSub(second)!!.checkedAdd(second)!!, a)

        val oneSecondFromEpoch = UNIX_EPOCH.add(Duration.SECOND)
        val oneSecondFromEpoch2 = UNIX_EPOCH.add(Duration.fromMillis(500uL)).add(Duration.fromMillis(500uL))
        assertEquals(oneSecondFromEpoch, oneSecondFromEpoch2)

        var maybeT: SystemTime? = SystemTime.UNIX_EPOCH
        val maxDuration = Duration.fromSecs(ULong.MAX_VALUE)
        repeat(2) {
            maybeT = maybeT?.checkedAdd(maxDuration)
        }
        assertNull(maybeT)

        val year = Duration.fromSecs(60uL * 60uL * 24uL * 365uL)
        assertEquals(a.add(year), a.checkedAdd(year))
    }

    @Test
    fun systemTimeElapsed() {
        val a = SystemTime.now()
        val res = a.elapsed()
        assertTrue(res.isOk() || res.isErr())
    }

    @Test
    fun sinceEpoch() {
        val ts = SystemTime.now()
        val a = ts.durationSince(UNIX_EPOCH.add(Duration.SECOND)).unwrap()
        val b = ts.durationSince(UNIX_EPOCH).unwrap()
        assertTrue(b > a)
        assertEquals(Duration.SECOND, b - a)

        val thirtyYears = Duration.SECOND * (60u * 60u * 24u * 365u * 30u)
        val hundredTwentyYears = thirtyYears * 4u
        assertTrue(a < hundredTwentyYears)
    }

    @Test
    fun bigMath() {
        val durations = listOf(Duration.fromSecs(Long.MAX_VALUE.toULong()), Duration.fromSecs(50uL))
        val sum = Duration.sum(durations.iterator())

        fun <T> checkAssociative(
            start: T?,
            op: (T, Duration) -> T?,
        ) {
            if (start != null) {
                var folded: T? = start
                for (d in durations) {
                    folded = folded?.let { op(it, d) }
                }
                assertEquals(op(start, sum), folded)
            }
        }

        checkAssociative(SystemTime.UNIX_EPOCH.checkedSub(Duration.fromSecs(100uL))) { t, d -> t.checkedAdd(d) }
        checkAssociative(SystemTime.UNIX_EPOCH.checkedAdd(Duration.fromSecs(100uL))) { t, d -> t.checkedSub(d) }

        val instant = Instant.now()
        checkAssociative(instant.checkedSub(Duration.fromSecs(100uL))) { t, d -> t.checkedAdd(d) }
        checkAssociative(instant.checkedSub(Duration.fromSecs(Long.MAX_VALUE.toULong()))) { t, d -> t.checkedAdd(d) }
        checkAssociative(instant.checkedAdd(Duration.fromSecs(100uL))) { t, d -> t.checkedSub(d) }
        checkAssociative(instant.checkedAdd(Duration.fromSecs(Long.MAX_VALUE.toULong()))) { t, d -> t.checkedSub(d) }
    }

    @Test
    fun systemTimeDurationSinceMaxRange() {
        val min = SystemTime.UNIX_EPOCH.sub(Duration.new(Long.MAX_VALUE.toULong() + 1uL, 0u))
        val max = SystemTime.UNIX_EPOCH.add(Duration.new(Long.MAX_VALUE.toULong(), 999_999_999u))

        assertEquals(SystemTime.MIN, min)
        assertEquals(SystemTime.MAX, max)

        val deltaA = max.durationSince(min).expect("durationSince overflow")
        val deltaB = min.durationSince(max).expectErr("durationSince overflow").duration()

        assertEquals(Duration.MAX, deltaA)
        assertEquals(Duration.MAX, deltaB)
    }

    @Test
    fun systemTimeMaxMin() {
        val minInterval = Duration.new(0uL, 1u)

        assertEquals(SystemTime.MAX, SystemTime.MAX.checkedAdd(Duration.ZERO))
        assertEquals(SystemTime.MAX, SystemTime.MAX.checkedSub(Duration.ZERO))
        assertEquals(SystemTime.MIN, SystemTime.MIN.checkedAdd(Duration.ZERO))
        assertEquals(SystemTime.MIN, SystemTime.MIN.checkedSub(Duration.ZERO))

        assertNull(SystemTime.MAX.checkedAdd(minInterval))
        assertTrue(SystemTime.MAX.checkedSub(minInterval) != null)
        assertTrue(SystemTime.MIN.checkedAdd(minInterval) != null)
        assertNull(SystemTime.MIN.checkedSub(minInterval))
    }

    @Test
    fun systemTimeSaturating() {
        assertEquals(SystemTime.MAX, SystemTime.MAX.saturatingAdd(Duration.ZERO))
        assertEquals(SystemTime.MAX, SystemTime.MAX.saturatingAdd(Duration.new(1uL, 0u)))
        assertNull(SystemTime.MAX.checkedAdd(Duration.new(1uL, 0u)))
        assertEquals(
            SystemTime.MAX.checkedSub(Duration.new(1uL, 0u)),
            SystemTime.MAX.saturatingSub(Duration.new(1uL, 0u)),
        )

        assertEquals(SystemTime.MIN, SystemTime.MIN.saturatingSub(Duration.ZERO))
        assertEquals(SystemTime.MIN, SystemTime.MIN.saturatingSub(Duration.new(1uL, 0u)))
        assertNull(SystemTime.MIN.checkedSub(Duration.new(1uL, 0u)))
        assertEquals(
            SystemTime.MIN.checkedAdd(Duration.new(1uL, 0u)),
            SystemTime.MIN.saturatingAdd(Duration.new(1uL, 0u)),
        )

        assertTrue(SystemTime.MAX.saturatingDurationSince(SystemTime.MIN) >= Duration.ZERO)
        assertEquals(Duration.ZERO, SystemTime.MAX.saturatingDurationSince(SystemTime.MAX))
        assertTrue(SystemTime.MAX.durationSince(SystemTime.MAX).isOk())
        assertEquals(Duration.ZERO, SystemTime.MIN.saturatingDurationSince(SystemTime.MAX))
        assertTrue(SystemTime.MIN.durationSince(SystemTime.MAX).isErr())
        assertEquals(
            Duration.new(1uL, 0u),
            SystemTime.UNIX_EPOCH.add(Duration.new(1uL, 0u)).saturatingDurationSince(SystemTime.UNIX_EPOCH),
        )
        assertEquals(
            Duration.ZERO,
            SystemTime.UNIX_EPOCH.saturatingDurationSince(SystemTime.UNIX_EPOCH.add(Duration.new(1uL, 0u))),
        )
    }
}
