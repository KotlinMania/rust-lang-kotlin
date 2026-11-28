// port-lint: tests coretests/tests/time.rs
package io.github.kotlinmania.rustlang.core.time

import io.github.kotlinmania.rustlang.core.U128
import io.github.kotlinmania.rustlang.core.num.f64.nextDown
import io.github.kotlinmania.rustlang.core.num.f64.nextUp
import io.github.kotlinmania.rustlang.core.result.Result
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TimeTest {
    @Test
    fun creation() {
        assertNotEquals(Duration.fromSecs(1uL), Duration.fromSecs(0uL))
        assertEquals(Duration.fromSecs(3uL), Duration.fromSecs(1uL) + Duration.fromSecs(2uL))
        assertEquals(
            Duration.new(4uL, 10u * 1_000_000u),
            Duration.fromMillis(10uL) + Duration.fromSecs(4uL),
        )
        assertEquals(Duration.new(4uL, 0u), Duration.fromMillis(4000uL))
    }

    @Test
    fun newOverflow() {
        assertFailsWith<IllegalStateException> {
            Duration.new(ULong.MAX_VALUE, 1_000_000_000u)
        }
    }

    @Test
    fun fromMinsOverflow() {
        val overflow = ULong.MAX_VALUE / 60uL + 1uL
        assertFailsWith<IllegalStateException> {
            Duration.fromMins(overflow)
        }
    }

    @Test
    fun fromHoursOverflow() {
        val overflow = ULong.MAX_VALUE / (60uL * 60uL) + 1uL
        assertFailsWith<IllegalStateException> {
            Duration.fromHours(overflow)
        }
    }

    @Test
    fun fromDaysOverflow() {
        val overflow = ULong.MAX_VALUE / (24uL * 60uL * 60uL) + 1uL
        assertFailsWith<IllegalStateException> {
            Duration.fromDays(overflow)
        }
    }

    @Test
    fun fromWeeksOverflow() {
        val overflow = ULong.MAX_VALUE / (7uL * 24uL * 60uL * 60uL) + 1uL
        assertFailsWith<IllegalStateException> {
            Duration.fromWeeks(overflow)
        }
    }

    @Test
    fun fromNanosU128Overflow() {
        val nanosPerSec = U128.fromULong(1_000_000_000uL)
        val overflow = (U128.fromULong(ULong.MAX_VALUE) * nanosPerSec) + (nanosPerSec - U128.ONE) + U128.ONE
        assertFailsWith<IllegalStateException> {
            Duration.fromNanosU128(overflow)
        }
    }

    @Test
    fun constructorWeeks() {
        assertEquals(Duration.fromSecs(7uL * 24uL * 60uL * 60uL), Duration.fromWeeks(1uL))
        assertEquals(Duration.ZERO, Duration.fromWeeks(0uL))
    }

    @Test
    fun constructorDays() {
        assertEquals(Duration.fromSecs(86_400uL), Duration.fromDays(1uL))
        assertEquals(Duration.ZERO, Duration.fromDays(0uL))
    }

    @Test
    fun constructorHours() {
        assertEquals(Duration.fromSecs(3_600uL), Duration.fromHours(1uL))
        assertEquals(Duration.ZERO, Duration.fromHours(0uL))
    }

    @Test
    fun constructorMinutes() {
        assertEquals(Duration.fromSecs(60uL), Duration.fromMins(1uL))
        assertEquals(Duration.ZERO, Duration.fromMins(0uL))
    }

    @Test
    fun secs() {
        assertEquals(0uL, Duration.new(0uL, 0u).asSecs())
        assertEquals(0uL, Duration.new(0uL, 500_000_005u).asSecs())
        assertEquals(1uL, Duration.new(0uL, 1_050_000_001u).asSecs())
        assertEquals(1uL, Duration.fromSecs(1uL).asSecs())
        assertEquals(0uL, Duration.fromMillis(999uL).asSecs())
        assertEquals(1uL, Duration.fromMillis(1001uL).asSecs())
        assertEquals(0uL, Duration.fromMicros(999_999uL).asSecs())
        assertEquals(1uL, Duration.fromMicros(1_000_001uL).asSecs())
        assertEquals(0uL, Duration.fromNanos(999_999_999uL).asSecs())
        assertEquals(1uL, Duration.fromNanos(1_000_000_001uL).asSecs())
        assertEquals(0uL, Duration.fromNanosU128(U128.fromULong(999_999_999uL)).asSecs())
        assertEquals(1uL, Duration.fromNanosU128(U128.fromULong(1_000_000_001uL)).asSecs())
    }

    @Test
    fun millis() {
        assertEquals(0u, Duration.new(0uL, 0u).subsecMillis())
        assertEquals(500u, Duration.new(0uL, 500_000_005u).subsecMillis())
        assertEquals(50u, Duration.new(0uL, 1_050_000_001u).subsecMillis())
        assertEquals(0u, Duration.fromSecs(1uL).subsecMillis())
        assertEquals(999u, Duration.fromMillis(999uL).subsecMillis())
        assertEquals(1u, Duration.fromMillis(1001uL).subsecMillis())
        assertEquals(999u, Duration.fromMicros(999_999uL).subsecMillis())
        assertEquals(1u, Duration.fromMicros(1_001_000uL).subsecMillis())
        assertEquals(999u, Duration.fromNanos(999_999_999uL).subsecMillis())
        assertEquals(1u, Duration.fromNanos(1_001_000_000uL).subsecMillis())
        assertEquals(999u, Duration.fromNanosU128(U128.fromULong(999_999_999uL)).subsecMillis())
        assertEquals(1u, Duration.fromNanosU128(U128.fromULong(1_001_000_001uL)).subsecMillis())
    }

    @Test
    fun micros() {
        assertEquals(0u, Duration.new(0uL, 0u).subsecMicros())
        assertEquals(500_000u, Duration.new(0uL, 500_000_005u).subsecMicros())
        assertEquals(50_000u, Duration.new(0uL, 1_050_000_001u).subsecMicros())
        assertEquals(0u, Duration.fromSecs(1uL).subsecMicros())
        assertEquals(999_000u, Duration.fromMillis(999uL).subsecMicros())
        assertEquals(1_000u, Duration.fromMillis(1001uL).subsecMicros())
        assertEquals(999_999u, Duration.fromMicros(999_999uL).subsecMicros())
        assertEquals(1u, Duration.fromMicros(1_000_001uL).subsecMicros())
        assertEquals(999_999u, Duration.fromNanos(999_999_999uL).subsecMicros())
        assertEquals(1u, Duration.fromNanos(1_000_001_000uL).subsecMicros())
        assertEquals(999_999u, Duration.fromNanosU128(U128.fromULong(999_999_999uL)).subsecMicros())
        assertEquals(1u, Duration.fromNanosU128(U128.fromULong(1_000_001_000uL)).subsecMicros())
    }

    @Test
    fun nanos() {
        assertEquals(0u, Duration.new(0uL, 0u).subsecNanos())
        assertEquals(5u, Duration.new(0uL, 5u).subsecNanos())
        assertEquals(1u, Duration.new(0uL, 1_000_000_001u).subsecNanos())
        assertEquals(0u, Duration.fromSecs(1uL).subsecNanos())
        assertEquals(999_000_000u, Duration.fromMillis(999uL).subsecNanos())
        assertEquals(1_000_000u, Duration.fromMillis(1001uL).subsecNanos())
        assertEquals(999_999_000u, Duration.fromMicros(999_999uL).subsecNanos())
        assertEquals(1000u, Duration.fromMicros(1_000_001uL).subsecNanos())
        assertEquals(999_999_999u, Duration.fromNanos(999_999_999uL).subsecNanos())
        assertEquals(1u, Duration.fromNanos(1_000_000_001uL).subsecNanos())
        assertEquals(999_999_999u, Duration.fromNanosU128(U128.fromULong(999_999_999uL)).subsecNanos())
        assertEquals(1u, Duration.fromNanosU128(U128.fromULong(1_000_000_001uL)).subsecNanos())
    }

    @Test
    fun absDiff() {
        assertEquals(Duration.new(1uL, 0u), Duration.new(2uL, 0u).absDiff(Duration.new(1uL, 0u)))
        assertEquals(Duration.new(1uL, 0u), Duration.new(1uL, 0u).absDiff(Duration.new(2uL, 0u)))
        assertEquals(Duration.new(0uL, 0u), Duration.new(1uL, 0u).absDiff(Duration.new(1uL, 0u)))
        assertEquals(Duration.new(0uL, 999_999_999u), Duration.new(1uL, 1u).absDiff(Duration.new(0uL, 2u)))
        assertEquals(Duration.new(1uL, 0u), Duration.new(1uL, 1u).absDiff(Duration.new(2uL, 1u)))
        assertEquals(Duration.ZERO, Duration.MAX.absDiff(Duration.MAX))
        assertEquals(Duration.ZERO, Duration.ZERO.absDiff(Duration.ZERO))
        assertEquals(Duration.MAX, Duration.MAX.absDiff(Duration.ZERO))
        assertEquals(Duration.MAX, Duration.ZERO.absDiff(Duration.MAX))
    }

    @Test
    fun add() {
        assertEquals(Duration.new(0uL, 1u), Duration.new(0uL, 0u) + Duration.new(0uL, 1u))
        assertEquals(Duration.new(1uL, 1u), Duration.new(0uL, 500_000_000u) + Duration.new(0uL, 500_000_001u))
    }

    @Test
    fun checkedAdd() {
        assertEquals(Duration.new(0uL, 1u), Duration.new(0uL, 0u).checkedAdd(Duration.new(0uL, 1u)))
        assertEquals(
            Duration.new(1uL, 1u),
            Duration.new(0uL, 500_000_000u).checkedAdd(Duration.new(0uL, 500_000_001u)),
        )
        assertNull(Duration.new(1uL, 0u).checkedAdd(Duration.new(ULong.MAX_VALUE, 0u)))
    }

    @Test
    fun saturatingAdd() {
        assertEquals(Duration.new(0uL, 1u), Duration.new(0uL, 0u).saturatingAdd(Duration.new(0uL, 1u)))
        assertEquals(
            Duration.new(1uL, 1u),
            Duration.new(0uL, 500_000_000u).saturatingAdd(Duration.new(0uL, 500_000_001u)),
        )
        assertEquals(Duration.MAX, Duration.new(1uL, 0u).saturatingAdd(Duration.new(ULong.MAX_VALUE, 0u)))
    }

    @Test
    fun sub() {
        assertEquals(Duration.new(0uL, 1u), Duration.new(0uL, 1u) - Duration.new(0uL, 0u))
        assertEquals(Duration.new(0uL, 1u), Duration.new(0uL, 500_000_001u) - Duration.new(0uL, 500_000_000u))
        assertEquals(Duration.new(0uL, 999_999_999u), Duration.new(1uL, 0u) - Duration.new(0uL, 1u))
    }

    @Test
    fun checkedSub() {
        assertEquals(Duration.NANOSECOND, Duration.NANOSECOND.checkedSub(Duration.ZERO))
        assertEquals(
            Duration.new(0uL, 999_999_999u),
            Duration.SECOND.checkedSub(Duration.NANOSECOND),
        )
        assertNull(Duration.ZERO.checkedSub(Duration.NANOSECOND))
        assertNull(Duration.ZERO.checkedSub(Duration.SECOND))
    }

    @Test
    fun saturatingSub() {
        assertEquals(Duration.NANOSECOND, Duration.NANOSECOND.saturatingSub(Duration.ZERO))
        assertEquals(
            Duration.new(0uL, 999_999_999u),
            Duration.SECOND.saturatingSub(Duration.NANOSECOND),
        )
        assertEquals(Duration.ZERO, Duration.ZERO.saturatingSub(Duration.NANOSECOND))
        assertEquals(Duration.ZERO, Duration.ZERO.saturatingSub(Duration.SECOND))
    }

    @Test
    fun subBad1() {
        assertFailsWith<IllegalStateException> {
            Duration.new(0uL, 0u) - Duration.new(0uL, 1u)
        }
    }

    @Test
    fun subBad2() {
        assertFailsWith<IllegalStateException> {
            Duration.new(0uL, 0u) - Duration.new(1uL, 0u)
        }
    }

    @Test
    fun mul() {
        assertEquals(Duration.new(0uL, 2u), Duration.new(0uL, 1u) * 2u)
        assertEquals(Duration.new(3uL, 3u), Duration.new(1uL, 1u) * 3u)
        assertEquals(Duration.new(2uL, 4u), Duration.new(0uL, 500_000_001u) * 4u)
        assertEquals(Duration.new(2000uL, 4000u), Duration.new(0uL, 500_000_001u) * 4000u)
    }

    @Test
    fun checkedMul() {
        assertEquals(Duration.new(0uL, 2u), Duration.new(0uL, 1u).checkedMul(2u))
        assertEquals(Duration.new(3uL, 3u), Duration.new(1uL, 1u).checkedMul(3u))
        assertEquals(Duration.new(2uL, 4u), Duration.new(0uL, 500_000_001u).checkedMul(4u))
        assertEquals(Duration.new(2000uL, 4000u), Duration.new(0uL, 500_000_001u).checkedMul(4000u))
        assertNull(Duration.new(ULong.MAX_VALUE - 1uL, 0u).checkedMul(2u))
    }

    @Test
    fun saturatingMul() {
        assertEquals(Duration.new(0uL, 2u), Duration.new(0uL, 1u).saturatingMul(2u))
        assertEquals(Duration.new(3uL, 3u), Duration.new(1uL, 1u).saturatingMul(3u))
        assertEquals(Duration.new(2uL, 4u), Duration.new(0uL, 500_000_001u).saturatingMul(4u))
        assertEquals(Duration.new(2000uL, 4000u), Duration.new(0uL, 500_000_001u).saturatingMul(4000u))
        assertEquals(Duration.MAX, Duration.new(ULong.MAX_VALUE - 1uL, 0u).saturatingMul(2u))
    }

    @Test
    fun div() {
        assertEquals(Duration.new(0uL, 0u), Duration.new(0uL, 1u) / 2u)
        assertEquals(Duration.new(0uL, 333_333_333u), Duration.new(1uL, 1u) / 3u)
        assertEquals(Duration.new(0uL, 142_857_143u), Duration.new(1uL, 1u) / 7u)
        assertEquals(Duration.new(0uL, 999_999_990u), Duration.new(99uL, 999_999_000u) / 100u)
    }

    @Test
    fun divDurationF32() {
        assertEquals(0.0f, Duration.ZERO.divDurationF32(Duration.MAX))
        assertEquals(Float.POSITIVE_INFINITY, Duration.MAX.divDurationF32(Duration.ZERO))
        assertEquals(2.0f, (Duration.SECOND * 2u).divDurationF32(Duration.SECOND))
        assertTrue(Duration.ZERO.divDurationF32(Duration.ZERO).isNaN())
        assertTrue(Duration.MAX.divDurationF32(Duration.NANOSECOND) > 10.0f.pow(28.0f))
        assertTrue(Duration.NANOSECOND.divDurationF32(Duration.MAX) < 0.1f)
    }

    @Test
    fun divDurationF64() {
        assertEquals(0.0, Duration.ZERO.divDurationF64(Duration.MAX))
        assertEquals(Double.POSITIVE_INFINITY, Duration.MAX.divDurationF64(Duration.ZERO))
        assertEquals(2.0, (Duration.SECOND * 2u).divDurationF64(Duration.SECOND))
        assertTrue(Duration.ZERO.divDurationF64(Duration.ZERO).isNaN())
        assertTrue(Duration.MAX.divDurationF64(Duration.NANOSECOND) > 10.0.pow(28.0))
        assertTrue(Duration.NANOSECOND.divDurationF64(Duration.MAX) < 0.1)
    }

    @Test
    fun checkedDiv() {
        assertEquals(Duration.new(1uL, 0u), Duration.new(2uL, 0u).checkedDiv(2u))
        assertEquals(Duration.new(0uL, 500_000_000u), Duration.new(1uL, 0u).checkedDiv(2u))
        assertNull(Duration.new(2uL, 0u).checkedDiv(0u))
    }

    @Test
    fun correctSum() {
        val durations =
            listOf(
                Duration.new(1uL, 999_999_999u),
                Duration.new(2uL, 999_999_999u),
                Duration.new(0uL, 999_999_999u),
                Duration.new(0uL, 999_999_999u),
                Duration.new(0uL, 999_999_999u),
                Duration.new(5uL, 0u),
            )
        val sum = Duration.sum(durations.iterator())
        assertEquals(Duration.new(1uL + 2uL + 5uL + 4uL, 1_000_000_000u - 5u), sum)
    }

    @Test
    fun debugFormattingUnitsAndDisplaySeconds() {
        assertEquals("7s", Duration.new(7uL, 0u).toString())
        assertEquals("7.1s", Duration.new(7uL, 100_000_000u).toString())
        assertEquals("7.00001s", Duration.new(7uL, 10_000u).toString())
        assertEquals("7.000000001s", Duration.new(7uL, 1u).toString())
        assertEquals("7.123456789s", Duration.new(7uL, 123_456_789u).toString())

        assertEquals("7ms", Duration.new(0uL, 7_000_000u).toString())
        assertEquals("7.1ms", Duration.new(0uL, 7_100_000u).toString())
        assertEquals("7.123456ms", Duration.new(0uL, 7_123_456u).toString())

        assertEquals("7µs", Duration.new(0uL, 7_000u).toString())
        assertEquals("7.1µs", Duration.new(0uL, 7_100u).toString())
        assertEquals("7.123µs", Duration.new(0uL, 7_123u).toString())

        assertEquals("0ns", Duration.new(0uL, 0u).toString())
        assertEquals("1ns", Duration.new(0uL, 1u).toString())
        assertEquals("999ns", Duration.new(0uL, 999u).toString())

        assertEquals("18446744073709551615.123456789s", Duration.new(ULong.MAX_VALUE, 123_456_789u).toString())
        assertEquals("0.0071s", Duration.new(0uL, 7_100_000u).displaySeconds().toString())
        assertEquals("0.999123456s", Duration.new(0uL, 999_123_456u).displaySeconds().toString())
        assertEquals("5s", Duration.new(5uL, 0u).displaySeconds().toString())
    }

    @Test
    fun fmtDecimalPrecisionAndRoundToEven() {
        fun renderSecs(
            secs: ULong,
            nanos: UInt,
            precision: Int?,
            width: Int? = null,
        ): String =
            buildString {
                fmtDecimal(this, secs, nanos, NANOS_PER_SEC / 10u, "", "s", precision = precision, width = width)
            }

        assertEquals("18446744073709551616s", renderSecs(ULong.MAX_VALUE, 999_999_999u, precision = 0))
        assertEquals("18446744073709551616s", renderSecs(ULong.MAX_VALUE, 500_000_000u, precision = 0))
        assertEquals("18446744073709551615s", renderSecs(ULong.MAX_VALUE, 499_999_999u, precision = 0))
        assertEquals("18446744073709551616.000s", renderSecs(ULong.MAX_VALUE, 999_500_000u, precision = 3))
        assertEquals("18446744073709551615.999s", renderSecs(ULong.MAX_VALUE, 999_499_999u, precision = 3))

        // Round-ties-to-even checks.
        assertEquals("2s", renderSecs(1uL, 500_000_000u, precision = 0))
        assertEquals("2s", renderSecs(2uL, 500_000_000u, precision = 0))
        assertEquals("2.10s", renderSecs(2uL, 105_000_000u, precision = 2))
        assertEquals("4.00100000000000000000s", renderSecs(4uL, 1_000_000u, precision = 20))
        assertEquals("5s       ", renderSecs(5uL, 0u, precision = null, width = 9))
    }

    @Test
    fun durationConst() {
        val duration = Duration.new(0uL, 123_456_789u)
        assertEquals(123u, duration.subsecMillis())
        assertEquals(123_456u, duration.subsecMicros())
        assertEquals(123_456_789u, duration.subsecNanos())
        assertTrue(Duration.ZERO.isZero())
        assertEquals(1uL, Duration.SECOND.asSecs())
        assertEquals(Duration.SECOND, Duration.fromSecs(1uL))
        assertEquals(1.0f, Duration.SECOND.asSecsF32())
        assertEquals(1.0, Duration.SECOND.asSecsF64())
        assertEquals(U128.fromULong(1_000uL), Duration.SECOND.asMillis())
        assertEquals(Duration.SECOND, Duration.fromMillis(1_000uL))
        assertEquals(U128.fromULong(1_000_000uL), Duration.SECOND.asMicros())
        assertEquals(Duration.SECOND, Duration.fromMicros(1_000_000uL))
        val nanos = Duration.SECOND.asNanos()
        assertEquals(U128.fromULong(1_000_000_000uL), nanos)
        assertEquals(Duration.SECOND, Duration.fromNanos(1_000_000_000uL))
        assertEquals(Duration.SECOND, Duration.fromNanosU128(nanos))

        val maxDur = Duration.new(ULong.MAX_VALUE, 999_999_999u)
        assertNull(maxDur.checkedAdd(Duration.SECOND))
        assertNull(Duration.ZERO.checkedSub(Duration.SECOND))
        assertEquals(Duration.SECOND, Duration.SECOND.checkedMul(1u))
        assertEquals(1.0f, Duration.SECOND.divDurationF32(Duration.SECOND))
        assertEquals(1.0, Duration.SECOND.divDurationF64(Duration.SECOND))
        assertEquals(maxDur, maxDur.saturatingAdd(Duration.SECOND))
        assertEquals(Duration.ZERO, Duration.ZERO.saturatingSub(Duration.SECOND))
        assertEquals(maxDur, maxDur.saturatingMul(2u))
    }

    @Test
    fun fromNegZero() {
        val f32Res = Duration.tryFromSecsF32(-0.0f)
        assertTrue(f32Res is Result.Ok)
        assertEquals(Duration.ZERO, f32Res.unwrap())

        val f64Res = Duration.tryFromSecsF64(-0.0)
        assertTrue(f64Res is Result.Ok)
        assertEquals(Duration.ZERO, f64Res.unwrap())

        assertEquals(Duration.ZERO, Duration.fromSecsF32(-0.0f))
        assertEquals(Duration.ZERO, Duration.fromSecsF64(-0.0))
    }

    @Test
    fun durationFpPanicsAndBoundaries() {
        assertFailsWith<IllegalStateException> { Duration.NANOSECOND.mulF64(Double.NaN) }
        assertFailsWith<IllegalStateException> { Duration.NANOSECOND.mulF64(Double.POSITIVE_INFINITY) }
        assertFailsWith<IllegalStateException> { Duration.NANOSECOND.mulF64(Double.NEGATIVE_INFINITY) }
        assertFailsWith<IllegalStateException> { Duration.NANOSECOND.divF64(Double.NaN) }
        assertFailsWith<IllegalStateException> { Duration.NANOSECOND.divF64(0.0) }
        assertFailsWith<IllegalStateException> { Duration.NANOSECOND.divF64(-0.0) }
        assertFailsWith<IllegalStateException> { Duration.NANOSECOND.divF64(-Double.MAX_VALUE) }

        val tooLargeDivisor: Double = (Duration.MAX.asSecsF64() * 2e9).nextUp()
        val smallestNegFactor: Double = (0.0.nextDown() * 0.5e9).nextUp()

        assertEquals(Duration.ZERO, Duration.MAX.mulF64(0.0))
        assertEquals(Duration.ZERO, Duration.MAX.mulF64(-0.0))
        assertEquals(Duration.ZERO, Duration.MAX.divF64(tooLargeDivisor))
        assertEquals(Duration.NANOSECOND, Duration.MAX.divF64(tooLargeDivisor.nextDown()))
        assertEquals(Duration.ZERO, Duration.MAX.divF64(Double.POSITIVE_INFINITY))
        assertEquals(Duration.ZERO, Duration.MAX.divF64(Double.NEGATIVE_INFINITY))
        assertEquals(Duration.ZERO, Duration.NANOSECOND.mulF64(smallestNegFactor))

        assertFailsWith<IllegalStateException> {
            Duration.NANOSECOND.mulF64(smallestNegFactor.nextDown())
        }
    }
}
