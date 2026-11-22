// port-lint: source fmt/builders.rs
package io.github.kotlinmania.rustlang.core.fmt

/**
 * Formats a single field or entry into the provided buffer.
 */
public fun interface DebugValueFormatter {
    public fun format(out: StringBuilder)
}

/**
 * A builder to help with debug formatting of structured values.
 */
public class DebugStruct(
    private val out: StringBuilder,
    private val name: String,
) {
    private val fields: MutableList<String> = mutableListOf()

    public fun field(name: String, value: Any?): DebugStruct =
        apply {
            fields.add("$name: $value")
        }

    public fun fieldWith(name: String, valueFmt: DebugValueFormatter): DebugStruct =
        apply {
            val rendered = StringBuilder()
            valueFmt.format(rendered)
            fields.add("$name: $rendered")
        }

    public fun finish() {
        if (fields.isEmpty()) {
            out.append(name)
        } else {
            out.append("$name { ${fields.joinToString(", ")} }")
        }
    }

    public fun finishNonExhaustive() {
        fields.add("..")
        finish()
    }
}

/**
 * A builder to help with debug formatting of tuple values.
 */
public class DebugTuple(
    private val out: StringBuilder,
    private val name: String,
) {
    private val fields: MutableList<String> = mutableListOf()

    public fun field(value: Any?): DebugTuple =
        apply {
            fields.add(value.toString())
        }

    public fun fieldWith(valueFmt: DebugValueFormatter): DebugTuple =
        apply {
            val rendered = StringBuilder()
            valueFmt.format(rendered)
            fields.add(rendered.toString())
        }

    public fun finish() {
        if (fields.isEmpty()) {
            out.append(name)
        } else if (name.isEmpty()) {
            out.append("(${fields.joinToString(", ")})")
        } else {
            out.append("$name(${fields.joinToString(", ")})")
        }
    }

    public fun finishNonExhaustive() {
        fields.add("..")
        finish()
    }
}

/**
 * A builder to help with debug formatting of list sequences.
 */
public class DebugList(
    private val out: StringBuilder,
) {
    private val entriesList: MutableList<String> = mutableListOf()

    public fun entry(value: Any?): DebugList =
        apply {
            entriesList.add(value.toString())
        }

    public fun entryWith(valueFmt: DebugValueFormatter): DebugList =
        apply {
            val rendered = StringBuilder()
            valueFmt.format(rendered)
            entriesList.add(rendered.toString())
        }

    public fun entries(values: Iterable<Any?>): DebugList =
        apply {
            for (item in values) {
                entriesList.add(item.toString())
            }
        }

    public fun finish() {
        out.append("[${entriesList.joinToString(", ")}]")
    }

    public fun finishNonExhaustive() {
        entriesList.add("..")
        finish()
    }
}

/**
 * A builder to help with debug formatting of set collections.
 */
public class DebugSet(
    private val out: StringBuilder,
) {
    private val entriesList: MutableList<String> = mutableListOf()

    public fun entry(value: Any?): DebugSet =
        apply {
            entriesList.add(value.toString())
        }

    public fun entryWith(valueFmt: DebugValueFormatter): DebugSet =
        apply {
            val rendered = StringBuilder()
            valueFmt.format(rendered)
            entriesList.add(rendered.toString())
        }

    public fun entries(values: Iterable<Any?>): DebugSet =
        apply {
            for (item in values) {
                entriesList.add(item.toString())
            }
        }

    public fun finish() {
        if (entriesList.isEmpty()) {
            out.append("{}")
        } else {
            out.append("{${entriesList.joinToString(", ")}}")
        }
    }

    public fun finishNonExhaustive() {
        entriesList.add("..")
        finish()
    }
}

/**
 * A builder to help with debug formatting of key-value maps.
 */
public class DebugMap(
    private val out: StringBuilder,
) {
    private val pairs: MutableList<String> = mutableListOf()
    private var pendingKey: String? = null

    public fun entry(key: Any?, value: Any?): DebugMap =
        apply {
            check(pendingKey == null) { "DebugMap.entry called while a key is awaiting its value" }
            pairs.add("$key: $value")
        }

    public fun key(key: Any?): DebugMap =
        apply {
            check(pendingKey == null) { "DebugMap.key called twice without a matching value" }
            pendingKey = key.toString()
        }

    public fun keyWith(keyFmt: DebugValueFormatter): DebugMap =
        apply {
            check(pendingKey == null) { "DebugMap.keyWith called twice without a matching value" }
            val rendered = StringBuilder()
            keyFmt.format(rendered)
            pendingKey = rendered.toString()
        }

    public fun value(value: Any?): DebugMap =
        apply {
            val currentKey = checkNotNull(pendingKey) { "DebugMap.value called before key" }
            pendingKey = null
            pairs.add("$currentKey: $value")
        }

    public fun valueWith(valueFmt: DebugValueFormatter): DebugMap =
        apply {
            val currentKey = checkNotNull(pendingKey) { "DebugMap.valueWith called before key" }
            pendingKey = null
            val rendered = StringBuilder()
            valueFmt.format(rendered)
            pairs.add("$currentKey: $rendered")
        }

    public fun entries(entries: Map<*, *>): DebugMap =
        apply {
            for ((k, v) in entries) {
                entry(k, v)
            }
        }

    public fun finish() {
        check(pendingKey == null) { "DebugMap.finish called with an incomplete key entry" }
        if (pairs.isEmpty()) {
            out.append("{}")
        } else {
            out.append("{${pairs.joinToString(", ")}}")
        }
    }

    public fun finishNonExhaustive() {
        check(pendingKey == null) { "DebugMap.finishNonExhaustive called with an incomplete key entry" }
        pairs.add("..")
        finish()
    }
}
