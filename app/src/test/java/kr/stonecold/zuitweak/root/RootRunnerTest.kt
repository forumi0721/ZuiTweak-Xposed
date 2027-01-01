package kr.stonecold.zuitweak.root

import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class RootRunnerTest {
    @Test fun capturesStdoutAndStderrSeparately() = runBlocking {
        val runner = SuRootRunner { ProcessBuilder("sh", "-c", "echo out; echo err >&2; exit 7").start() }
        val result = runner.run("id", 2000)
        assertEquals(7, result.exitCode)
        assertEquals("out", result.output.trim())
        assertEquals("err", result.error.trim())
    }
    @Test fun terminatesTimedOutProcess() = runBlocking {
        val runner = SuRootRunner { ProcessBuilder("sh", "-c", "sleep 5").start() }
        assertTrue(runner.run("id", 100).timedOut)
    }
    @Test fun cancellationDoesNotHang() = runBlocking {
        val runner = SuRootRunner { ProcessBuilder("sh", "-c", "sleep 5").start() }
        val job = launch { runner.run("id", 10000) }
        delay(100)
        job.cancelAndJoin()
        assertTrue(job.isCancelled)
    }
}
