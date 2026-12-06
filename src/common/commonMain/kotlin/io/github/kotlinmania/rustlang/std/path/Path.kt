// port-lint: source path.rs
package io.github.kotlinmania.rustlang.std.path

import io.github.kotlinmania.rustlang.core.borrow.Borrow
import io.github.kotlinmania.rustlang.core.convert.AsRef
import io.github.kotlinmania.rustlang.core.ops.deref.Deref
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.std.ffi.OsStr
import io.github.kotlinmania.rustlang.std.ffi.OsString

private fun isSeparatorChar(ch: Char): Boolean = ch == '/' || ch == '\\'

private fun isAbsolutePathString(raw: String): Boolean {
    if (raw.startsWith("/") || raw.startsWith("\\")) {
        return true
    }
    return raw.length >= 3 &&
        raw[0].isLetter() &&
        raw[1] == ':' &&
        isSeparatorChar(raw[2])
}

private fun trimTrailingSeparators(raw: String): String {
    var end = raw.length
    while (end > 1 && isSeparatorChar(raw[end - 1])) {
        if (end == 3 && raw[0].isLetter() && raw[1] == ':') {
            break
        }
        end--
    }
    return raw.substring(0, end)
}

/**
 * Error returned from [Path.stripPrefix] if the prefix was not found.
 */
public class StripPrefixError {
    override fun toString(): String = "prefix not found"
}

/**
 * A slice of a path (akin to [str]).
 */
public open class Path internal constructor(
    internal open val inner: OsString,
) : AsRef<Path> {
    /**
     * Yields the underlying [OsStr] slice.
     */
    public open fun asOsStr(): OsStr = inner.asOsStr()

    /**
     * Yields a [String] slice if the [Path] is valid Unicode.
     */
    public open fun toStr(): String? = inner.toStr()

    /**
     * Converts a [Path] to a [String], replacing invalid UTF-8 sequences.
     */
    public open fun toStringLossy(): String = inner.toStringLossy()

    /**
     * Converts a [Path] into an owned [PathBuf].
     */
    public open fun toPathBuf(): PathBuf = PathBuf.from(this)

    /**
     * Returns `true` if the [Path] is absolute.
     */
    public open fun isAbsolute(): Boolean = isAbsolutePathString(toStringLossy())

    /**
     * Returns `true` if the [Path] is relative.
     */
    public open fun isRelative(): Boolean = !isAbsolute()

    /**
     * Returns the [Path] without its final component, if there is one.
     */
    public open fun parent(): Path? {
        val raw = trimTrailingSeparators(toStringLossy())
        if (raw.isEmpty() || raw == "/" || raw == "\\") {
            return null
        }
        val sepIdx = raw.lastIndexOfAny(charArrayOf('/', '\\'))
        if (sepIdx < 0) {
            return Path.new("")
        }
        if (sepIdx == 0) {
            return Path.new(raw.substring(0, 1))
        }
        if (sepIdx == 2 && raw[0].isLetter() && raw[1] == ':') {
            return Path.new(raw.substring(0, 3))
        }
        return Path.new(raw.substring(0, sepIdx))
    }

    /**
     * Returns the final component of the [Path], if there is one.
     */
    public open fun fileName(): OsStr? {
        val raw = trimTrailingSeparators(toStringLossy())
        if (raw.isEmpty() || raw == "/" || raw == "\\") {
            return null
        }
        val sepIdx = raw.lastIndexOfAny(charArrayOf('/', '\\'))
        val name = if (sepIdx >= 0) raw.substring(sepIdx + 1) else raw
        if (name.isEmpty() || name == "." || name == "..") {
            return null
        }
        return OsStr.new(name)
    }

    /**
     * Extracts the stem (non-extension) portion of [fileName].
     */
    public open fun fileStem(): OsStr? {
        val name = fileName()?.toStr() ?: return null
        val dotIdx = name.lastIndexOf('.')
        if (dotIdx <= 0) {
            return OsStr.new(name)
        }
        return OsStr.new(name.substring(0, dotIdx))
    }

    /**
     * Extracts the extension (without the leading dot) of [fileName].
     */
    public open fun extension(): OsStr? {
        val name = fileName()?.toStr() ?: return null
        val dotIdx = name.lastIndexOf('.')
        if (dotIdx <= 0 || dotIdx == name.length - 1) {
            return null
        }
        return OsStr.new(name.substring(dotIdx + 1))
    }

    /**
     * Creates an owned [PathBuf] with [path] adjoined to `this`.
     */
    public open fun join(path: String): PathBuf {
        val buf = toPathBuf()
        buf.push(path)
        return buf
    }

    /**
     * Creates an owned [PathBuf] with [path] adjoined to `this`.
     */
    public open fun join(path: Path): PathBuf = join(path.toStringLossy())

    /**
     * Creates an owned [PathBuf] with [path] adjoined to `this`.
     */
    public open fun join(path: OsStr): PathBuf = join(path.toStringLossy())

    /**
     * Creates an owned [PathBuf] like `this` but with the given file name.
     */
    public open fun withFileName(fileName: String): PathBuf {
        val buf = toPathBuf()
        buf.setFileName(fileName)
        return buf
    }

    /**
     * Creates an owned [PathBuf] like `this` but with the given extension.
     */
    public open fun withExtension(extension: String): PathBuf {
        val buf = toPathBuf()
        buf.setExtension(extension)
        return buf
    }

    /**
     * Returns a printable representation of the path.
     */
    public open fun display(): String = toStringLossy()

    /**
     * Returns a path that, when joined onto [base], yields `this`.
     */
    public open fun stripPrefix(base: String): Result<Path, StripPrefixError> {
        val selfRaw = trimTrailingSeparators(toStringLossy())
        val baseRaw = trimTrailingSeparators(base)
        if (selfRaw == baseRaw) {
            return Result.Ok(Path.new(""))
        }
        val prefix = if (baseRaw.endsWith("/") || baseRaw.endsWith("\\") || baseRaw.isEmpty()) baseRaw else "$baseRaw/"
        if (selfRaw.startsWith(prefix)) {
            return Result.Ok(Path.new(selfRaw.substring(prefix.length)))
        }
        return Result.Err(StripPrefixError())
    }

    /**
     * Returns a path that, when joined onto [base], yields `this`.
     */
    public open fun stripPrefix(base: Path): Result<Path, StripPrefixError> = stripPrefix(base.toStringLossy())

    override fun asRef(): Path = this

    override fun equals(other: Any?): Boolean = other is Path && this.inner == other.inner

    override fun hashCode(): Int = inner.hashCode()

    override fun toString(): String = toStringLossy()

    public companion object {
        /**
         * Wraps a [String] slice as a [Path] slice.
         */
        public fun new(s: String): Path = Path(OsString.from(s))

        /**
         * Wraps an [OsStr] slice as a [Path] slice.
         */
        public fun new(s: OsStr): Path = Path(s.toOsString())
    }
}

/**
 * An owned, mutable path (akin to [String]).
 */
public open class PathBuf private constructor(
    override val inner: OsString,
) : Path(inner),
    Deref<Path>,
    Borrow<Path> {
    /**
     * Coerces to a [Path] slice.
     */
    public open fun asPath(): Path = this

    /**
     * Extends `this` with [path].
     */
    public open fun push(path: String) {
        if (isAbsolutePathString(path)) {
            inner.clear()
            inner.push(path)
            return
        }
        val current = inner.toStringLossy()
        if (current.isNotEmpty() && !isSeparatorChar(current.last()) && path.isNotEmpty()) {
            inner.push("/")
        }
        inner.push(path)
    }

    /**
     * Extends `this` with [path].
     */
    public open fun push(path: Path) {
        push(path.toStringLossy())
    }

    /**
     * Extends `this` with [path].
     */
    public open fun push(path: OsStr) {
        push(path.toStringLossy())
    }

    /**
     * Truncates `this` to [parent]. Returns `false` if [parent] is `null`.
     */
    public open fun pop(): Boolean {
        val parentPath = parent() ?: return false
        inner.clear()
        inner.push(parentPath.asOsStr())
        return true
    }

    /**
     * Updates [fileName] to [fileName].
     */
    public open fun setFileName(fileName: String) {
        if (this.fileName() != null) {
            pop()
        }
        push(fileName)
    }

    /**
     * Updates [extension] to [extension].
     */
    public open fun setExtension(extension: String): Boolean {
        val stem = fileStem()?.toStr() ?: return false
        val newName = if (extension.isEmpty()) stem else "$stem.$extension"
        setFileName(newName)
        return true
    }

    /**
     * Clears the underlying buffer.
     */
    public open fun clear() {
        inner.clear()
    }

    /**
     * Consumes the [PathBuf], yielding its internal [OsString] storage.
     */
    public open fun intoOsString(): OsString = OsString.from(inner)

    override fun deref(): Path = this

    override fun borrow(): Path = this

    public companion object {
        /**
         * Allocates an empty [PathBuf].
         */
        public fun new(): PathBuf = PathBuf(OsString.new())

        /**
         * Converts a [String] into a [PathBuf].
         */
        public fun from(s: String): PathBuf = PathBuf(OsString.from(s))

        /**
         * Converts an [OsString] into a [PathBuf].
         */
        public fun from(s: OsString): PathBuf = PathBuf(OsString.from(s))

        /**
         * Converts an [OsStr] into a [PathBuf].
         */
        public fun from(s: OsStr): PathBuf = PathBuf(s.toOsString())

        /**
         * Converts a [Path] into a [PathBuf].
         */
        public fun from(p: Path): PathBuf = PathBuf(p.asOsStr().toOsString())
    }
}
