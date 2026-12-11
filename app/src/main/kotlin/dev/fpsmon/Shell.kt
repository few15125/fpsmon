package dev.fpsmon

interface Shell { fun exec(cmd: String): String }

class RootShell : Shell {
    override fun exec(cmd: String): String {
        val p = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
        return p.inputStream.bufferedReader().readText().also { p.waitFor() }
    }
}
