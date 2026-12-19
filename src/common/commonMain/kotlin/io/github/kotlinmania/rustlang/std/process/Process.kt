// port-lint: source process.rs
package io.github.kotlinmania.rustlang.std.process

import io.github.kotlinmania.rustlang.core.io.error.Result
import io.github.kotlinmania.rustlang.std.ffi.OsStr
import io.github.kotlinmania.rustlang.std.path.Path
import io.github.kotlinmania.rustlang.std.sys.os.stdOsRunCommand
import io.github.kotlinmania.rustlang.core.result.Result as RustResult

/**
 * Describes the result of a process after it has terminated.
 */
public open class ExitStatus internal constructor(
    private val exitCode: Int,
    private val terminatedBySignal: Boolean,
) {
    /**
     * Was termination successful? Signal termination is not considered a success,
     * and success is defined as a zero exit status.
     */
    public open fun success(): Boolean = !terminatedBySignal && exitCode == 0

    /**
     * Returns the exit code of the process, if any.
     */
    public open fun code(): Int? = if (terminatedBySignal) null else exitCode

    override fun equals(other: Any?): Boolean =
        other is ExitStatus &&
            exitCode == other.exitCode &&
            terminatedBySignal == other.terminatedBySignal

    override fun hashCode(): Int = 31 * exitCode + terminatedBySignal.hashCode()

    override fun toString(): String =
        if (terminatedBySignal) "signal: $exitCode" else "exit status: $exitCode"
}

/**
 * The output of a finished process.
 */
public open class Output(
    public val status: ExitStatus,
    public val stdout: List<UByte>,
    public val stderr: List<UByte>,
) {
    override fun equals(other: Any?): Boolean =
        other is Output &&
            status == other.status &&
            stdout == other.stdout &&
            stderr == other.stderr

    override fun hashCode(): Int {
        var result = status.hashCode()
        result = 31 * result + stdout.hashCode()
        result = 31 * result + stderr.hashCode()
        return result
    }

    override fun toString(): String =
        "Output { status: $status, stdout_len: ${stdout.size}, stderr_len: ${stderr.size} }"
}

/**
 * A process builder, providing fine-grained control over how a new process should be spawned.
 */
public open class Command private constructor(
    private val programName: String,
) {
    private val argList: MutableList<String> = mutableListOf()
    private val envMutations: MutableMap<String, String?> = linkedMapOf()
    private var clearEnv: Boolean = false
    private var workingDir: String? = null

    /**
     * Adds an argument to pass to the program.
     */
    public open fun arg(arg: String): Command {
        argList.add(arg)
        return this
    }

    /**
     * Adds a [Path] argument to pass to the program.
     */
    public open fun arg(arg: Path): Command = arg(arg.toStringLossy())

    /**
     * Adds an [OsStr] argument to pass to the program.
     */
    public open fun arg(arg: OsStr): Command = arg(arg.toStringLossy())

    /**
     * Adds multiple arguments to pass to the program.
     */
    public open fun args(args: Iterable<String>): Command {
        argList.addAll(args)
        return this
    }

    /**
     * Inserts or updates an explicit environment variable mapping.
     */
    public open fun env(
        key: String,
        value: String,
    ): Command {
        envMutations[key] = value
        return this
    }

    /**
     * Inserts or updates multiple explicit environment variable mappings.
     */
    public open fun envs(vars: Iterable<Pair<String, String>>): Command {
        for ((k, v) in vars) {
            envMutations[k] = v
        }
        return this
    }

    /**
     * Removes an explicitly set environment variable or prevents it from being inherited.
     */
    public open fun envRemove(key: String): Command {
        envMutations[key] = null
        return this
    }

    /**
     * Clears the entire environment map for the child process.
     */
    public open fun envClear(): Command {
        clearEnv = true
        envMutations.clear()
        return this
    }

    /**
     * Sets the working directory for the child process.
     */
    public open fun currentDir(dir: String): Command {
        workingDir = dir
        return this
    }

    /**
     * Sets the working directory for the child process from a [Path].
     */
    public open fun currentDir(dir: Path): Command = currentDir(dir.toStringLossy())

    /**
     * Returns the path to the program that was given to [Command.new].
     */
    public open fun getProgram(): String = programName

    /**
     * Returns an immutable view of the arguments that will be passed to the program.
     */
    public open fun getArgs(): List<String> = argList.toList()

    /**
     * Returns the working directory for the child process, if set.
     */
    public open fun getCurrentDir(): String? = workingDir

    /**
     * Executes the command as a child process, waiting for it to finish and collecting all of its output.
     */
    public open fun output(): Result<Output> {
        val setPairs = mutableListOf<Pair<String, String>>()
        val removeKeys = mutableListOf<String>()
        for ((k, v) in envMutations) {
            if (v != null) {
                setPairs.add(k to v)
            } else {
                removeKeys.add(k)
            }
        }
        return when (val res = stdOsRunCommand(programName, argList, workingDir, clearEnv, setPairs, removeKeys)) {
            is RustResult.Ok<*, *> -> {
                val out = res.okValue()
                RustResult.Ok(
                    Output(
                        status = ExitStatus(out.exitCode, out.terminatedBySignal),
                        stdout = out.stdout,
                        stderr = out.stderr,
                    ),
                )
            }
            is RustResult.Err<*, *> -> RustResult.Err(res.errValue())
        }
    }

    /**
     * Executes a command as a child process, waiting for it to finish and collecting its status.
     */
    public open fun status(): Result<ExitStatus> =
        when (val res = output()) {
            is RustResult.Ok<*, *> -> RustResult.Ok(res.okValue().status)
            is RustResult.Err<*, *> -> RustResult.Err(res.errValue())
        }

    public companion object {
        /**
         * Constructs a new [Command] for launching the program at path [program].
         */
        public fun new(program: String): Command = Command(program)

        /**
         * Constructs a new [Command] for launching the program at [Path] [program].
         */
        public fun new(program: Path): Command = Command(program.toStringLossy())

        /**
         * Constructs a new [Command] for launching the program at [OsStr] [program].
         */
        public fun new(program: OsStr): Command = Command(program.toStringLossy())
    }
}

/**
 * Terminates the process in an abnormal fashion (`std::process::abort`).
 *
 * In Kotlin Multiplatform common code this throws a fatal [Error] so callers and tests
 * across JVM, JS, Wasm, and Native observe an unrecoverable abort.
 */
public fun abort(): Nothing = throw Error("process aborted")
