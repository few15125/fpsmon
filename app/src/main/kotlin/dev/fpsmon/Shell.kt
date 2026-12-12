package dev.fpsmon

interface Shell { fun exec(cmd: String): String }

class RootShell : Shell {
    private val p = ProcessBuilder("su").redirectErrorStream(true).start()
    private val w = p.outputStream.bufferedWriter()
    private val r = p.inputStream.bufferedReader()

    @Synchronized
    override fun exec(cmd: String): String {
        w.write("$cmd\necho\necho __END__\n"); w.flush()
        val sb = StringBuilder()
        while (true) {
            val l = r.readLine() ?: break
            if (l == "__END__") break
            sb.append(l).append('\n')
        }
        return sb.toString().also { Log.d("exec $cmd -> ${it.length}B") }
    }
}