// Talking to the TV, as Gradle tasks.
//
// The TV usually sits on a different VLAN than this Mac, so `tvConnect` forwards a local port to the
// set through a host that can reach it, then points adb at that local port. Every other task
// depends on it. No wrapper scripts, no Python: adb and ssh do the work.
//
// Set these for your own television. They are deliberately not baked into this file: pass them with
// -P, or put them in launcher/local.properties, which is ignored by git.
//
//   tvIp      the television's address on its own network
//   tvRouter  an ~/.ssh/config host that can reach the TV, used only when it is on another network
//   tvPort    adb port on the TV (default 5555)
//
//   ./gradlew tvInstall -PtvIp=192.168.1.50 -PtvRouter=my-router
//
// or, in launcher/local.properties:
//
//   tvIp=192.168.1.50
//   tvRouter=my-router

/** A value from launcher/local.properties, which is never committed. */
fun localSetting(key: String): String? =
    rootProject.file("local.properties")
        .takeIf { it.exists() }
        ?.let { file -> Regex("^${Regex.escape(key)}=(.*)$", RegexOption.MULTILINE).find(file.readText()) }
        ?.groupValues?.get(1)?.trim()
        ?.takeIf { it.isNotEmpty() }

val tvIp = (findProperty("tvIp") as String?) ?: localSetting("tvIp") ?: "192.168.1.50"
val tvRouter = (findProperty("tvRouter") as String?) ?: localSetting("tvRouter") ?: "my-router"
val tvPort = (findProperty("tvPort") as String?) ?: "5555"
val tvDevice = "127.0.0.1:$tvPort"

/** Never leave the TV with less than this after a push: it still has to install and cache. */
val MIN_FREE_BYTES = 500L * 1024 * 1024
val tvPackage = "me.damon.glasshome"

val adbExecutable: String by lazy {
    val local = rootProject.file("local.properties")
    val sdk = when
    {
        local.exists() -> Regex("sdk\\.dir=(.+)").find(local.readText())?.groupValues?.get(1)?.trim()
        else -> null
    } ?: System.getenv("ANDROID_HOME") ?: System.getenv("ANDROID_SDK_ROOT")
    ?: error("set sdk.dir in local.properties or ANDROID_HOME")
    "$sdk/platform-tools/adb"
}

/** Runs a command, prints what it said, and returns its exit code. */
fun exec(vararg command: String): Int
{
    val process = ProcessBuilder(*command).redirectErrorStream(true).start()
    val output = process.inputStream.bufferedReader().readText().trim()
    process.waitFor()
    if (output.isNotEmpty()) output.lines().forEach { logger.lifecycle("  $it") }
    return process.exitValue()
}

fun adb(vararg args: String): Int = exec(adbExecutable, "-s", tvDevice, *args)

/** A port that accepts a connection; on its own this does not prove the far end is alive. */
fun tunnelIsUp(): Boolean = try
{
    java.net.Socket("127.0.0.1", tvPort.toInt()).close()
    true
}
catch (error: Exception)
{
    false
}

/** True only when adb can actually run a command on the TV, not merely open a socket. */
fun deviceAnswers(): Boolean =
    exec(adbExecutable, "-s", tvDevice, "shell", "true") == 0

fun openTunnel()
{
    val started = exec(
        "ssh", "-f", "-N",
        "-L", "127.0.0.1:$tvPort:$tvIp:$tvPort",
        "-o", "BatchMode=yes",
        "-o", "ExitOnForwardFailure=yes",
        "-o", "ServerAliveInterval=15",
        "-o", "ServerAliveCountMax=3",
        tvRouter
    )
    check(started == 0) { "could not open the tunnel; is $tvRouter reachable?" }
    Thread.sleep(1_000)
}

fun closeStaleTunnel()
{
    if (!tunnelIsUp()) return
    logger.lifecycle("tunnel is stale; reopening")
    exec("pkill", "-f", "127.0.0.1:$tvPort:$tvIp:$tvPort")
    Thread.sleep(500)
}

tasks.register("tvConnect") {
    group = "tv"
    description = "Forward adb to the TV and register the device."

    doLast {
        if (!tunnelIsUp())
        {
            logger.lifecycle("tunnel 127.0.0.1:$tvPort -> $tvRouter -> $tvIp:$tvPort")
            openTunnel()
        }
        check(tunnelIsUp()) { "nothing listening on 127.0.0.1:$tvPort" }
        exec(adbExecutable, "connect", tvDevice)

        if (!deviceAnswers())
        {
            // The port was open but the far end was gone: rebuild the tunnel once.
            closeStaleTunnel()
            openTunnel()
            exec(adbExecutable, "connect", tvDevice)
            check(deviceAnswers()) {
                "the TV did not answer through the tunnel; check that $tvRouter can reach $tvIp"
            }
        }
    }
}

tasks.register("tvInstall") {
    group = "tv"
    description = "Build and install the launcher on the TV."
    dependsOn("assembleDebug", "tvConnect")

    doLast {
        val apk = layout.buildDirectory.file("outputs/apk/debug/app-debug.apk").get().asFile
        check(apk.exists()) { "no APK at $apk" }
        check(adb("install", "-r", apk.absolutePath) == 0) { "install failed" }
        adb("shell", "pm", "grant", tvPackage, "android.permission.ACCESS_FINE_LOCATION")
        // A reinstalled app loses its ahead-of-time output; the home screen is opened constantly.
        compileAheadOfTime()
    }
}

/**
 * Asks ART to compile the installed package ahead of time. A debug APK is debuggable, and ART
 * silently downgrades those to `verify` whatever filter is requested, so report which one it
 * actually used instead of implying `speed` worked.
 */
fun compileAheadOfTime()
{
    check(adb("shell", "cmd", "package", "compile", "-m", "speed", "-f", tvPackage) == 0) {
        "dex2oat compile failed"
    }
    val state = ProcessBuilder(adbExecutable, "-s", tvDevice, "shell", "dumpsys", "package", tvPackage)
        .redirectErrorStream(true).start().inputStream.bufferedReader().readText()
    val filter = Regex("status=(\\w+)").find(state)?.groupValues?.get(1) ?: "unknown"
    if (filter == "speed") logger.lifecycle("dex2oat: compiled for speed")
    else logger.warn("dex2oat: ART kept \"$filter\" (debuggable APK); a release build would compile for speed")
}

tasks.register("tvCompile") {
    group = "tv"
    description = "Compile the installed app ahead of time (dex2oat). Falls back to verify for debug APKs."
    dependsOn("tvConnect")

    doLast { compileAheadOfTime() }
}

tasks.register("tvLaunch") {
    group = "tv"
    description = "Open the launcher on the TV."
    dependsOn("tvConnect")

    doLast {
        adb("shell", "am", "force-stop", tvPackage)
        adb("shell", "am", "start", "-n", "$tvPackage/.ui.home.MainActivity")
    }
}

tasks.register("tvHome") {
    group = "tv"
    description = "Make the launcher the TV's Home app. Reversible: set-home-activity back to your old one."
    dependsOn("tvInstall")

    doLast {
        adb("shell", "cmd", "package", "set-home-activity", "--user", "0", tvPackage)
    }
}

tasks.register("tvTest") {
    group = "tv"
    description = "Run the instrumented tests on the TV and fail if any of them does."
    dependsOn("assembleDebug", "assembleDebugAndroidTest", "tvConnect")

    doLast {
        val app = layout.buildDirectory.file("outputs/apk/debug/app-debug.apk").get().asFile
        val test = layout.buildDirectory.file("outputs/apk/androidTest/debug/app-debug-androidTest.apk").get().asFile
        check(app.exists()) { "no app APK; run assembleDebug" }
        check(test.exists()) { "no test APK; run assembleDebugAndroidTest" }
        check(adb("install", "-r", app.absolutePath) == 0) { "app install failed" }
        check(adb("install", "-r", test.absolutePath) == 0) { "test install failed" }

        // connectedDebugAndroidTest reports failures its own XML does not contain on this device, so
        // the runner is driven directly and its summary parsed.
        val process = ProcessBuilder(
            adbExecutable, "-s", tvDevice, "shell", "am", "instrument", "-w",
            "$tvPackage.test/androidx.test.runner.AndroidJUnitRunner"
        ).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readLines()
        process.waitFor()
        output.filter { it.isNotBlank() }.takeLast(25).forEach { logger.lifecycle("  $it") }

        val summary = output.joinToString("\n")
        val failed = summary.contains("FAILURES!!!") || summary.contains("INSTRUMENTATION_FAILED") ||
                summary.contains("Error:") || !summary.contains("OK (")
        check(!failed) { "instrumented tests failed; see the runner output above" }
    }
}

/** The album on the TV: this app's own external folder, which needs no storage permission. */
val wallpaperDir = "/sdcard/Android/data/$tvPackage/files/wallpapers"

/** Free bytes on the partition holding [path], or -1 when the TV will not say. */
fun freeBytes(path: String): Long
{
    val process = ProcessBuilder(adbExecutable, "-s", tvDevice, "shell", "df", "-k", path)
        .redirectErrorStream(true).start()
    val output = process.inputStream.bufferedReader().readText()
    process.waitFor()
    val row = output.lines().lastOrNull { it.isNotBlank() } ?: return -1
    val available = row.trim().split(Regex("\\s+")).getOrNull(3)?.toLongOrNull() ?: return -1
    return available * 1024
}

tasks.register("tvWallpapers") {
    group = "tv"
    description = "Copy photos to the TV as wallpapers: -Pphotos=<folder>. They stay on the device, never in the repo."
    dependsOn("tvConnect")

    doLast {
        val source = (findProperty("photos") as String?) ?: error("pass -Pphotos=<folder>")
        val folder = file(source)
        check(folder.isDirectory) { "not a folder: $folder" }

        val magick = listOf("/opt/homebrew/bin/magick", "/usr/local/bin/magick", "/usr/bin/magick")
            .firstOrNull { File(it).canExecute() }
            ?: error("ImageMagick (magick) is what resizes the photos")

        val staged = layout.buildDirectory.dir("wallpapers").get().asFile
        staged.deleteRecursively()
        staged.mkdirs()

        val photos = folder.listFiles().orEmpty()
            .filter { it.isFile && it.extension.lowercase() in setOf("jpg", "jpeg", "png", "heic", "webp", "bmp") }
            .sortedBy { it.name }
        check(photos.isNotEmpty()) { "no photos in $folder" }

        photos.forEach { photo ->
            // One photo is on screen at a time, so a 1920x1080 centre crop is all the TV ever needs.
            // It also keeps the push quick and the slideshow cheap to decode.
            check(
                exec(
                    magick, photo.absolutePath,
                    "-auto-orient", "-resize", "1920x1080^", "-gravity", "center", "-extent", "1920x1080",
                    "-strip", "-quality", "82",
                    File(staged, photo.nameWithoutExtension + ".jpg").absolutePath
                ) == 0
            ) { "could not resize $photo" }
        }

        // Photos share the TV's only partition with everything else, so leave room behind rather
        // than quietly filling the set.
        val incoming = staged.listFiles().orEmpty().sumOf { it.length() }
        val free = freeBytes("/sdcard")
        if (free > 0)
        {
            logger.lifecycle("  album needs ${incoming / 1048576} MB; the TV has ${free / 1073741824} GB free")
            check(free - incoming > MIN_FREE_BYTES) {
                "that would leave under ${MIN_FREE_BYTES / 1048576} MB free on the TV; nothing was pushed"
            }
        }

        check(adb("shell", "mkdir", "-p", wallpaperDir) == 0) { "could not create $wallpaperDir" }
        check(adb("push", staged.absolutePath + "/.", wallpaperDir) == 0) { "push failed" }
        // adb writes these as the shell user, so the app that has to read them is "other". Widen the
        // files it just pushed. The directory is left alone: once the app has created it, it belongs
        // to the app, and only apps can reach this path at all (it is this package's own directory).
        adb("shell", "chmod", "a+rwX", "$wallpaperDir/*")
        logger.lifecycle("  ${photos.size} photos now in $wallpaperDir")
        val left = freeBytes("/sdcard")
        if (left > 0) logger.lifecycle("  ${left / 1073741824} GB still free")
    }
}

tasks.register("tvWallpapersClear") {
    group = "tv"
    description = "Remove every photo from the TV's wallpaper album."
    dependsOn("tvConnect")

    doLast {
        adb("shell", "rm", "-rf", wallpaperDir)
        logger.lifecycle("  cleared $wallpaperDir")
    }
}

/**
 * Uploads one directory of album directories through the AWS CLI, then pushes only the manifest.
 * Credentials stay in the AWS CLI's normal environment/profile, never in the APK or this repository.
 */
tasks.register("tvAlbum") {
    group = "tv"
    description = "Upload photo albums to S3-compatible storage: -Pphotos=<folder> -Pbucket=<bucket> -PpublicUrl=<https prefix>"
    dependsOn("tvConnect")

    doLast {
        val source = (findProperty("photos") as String?) ?: error("pass -Pphotos=<folder>")
        val bucket = (findProperty("bucket") as String?) ?: localSetting("albumBucket")
            ?: error("pass -Pbucket=<bucket> or set albumBucket in local.properties")
        val publicUrl = ((findProperty("publicUrl") as String?) ?: localSetting("albumPublicUrl"))
            ?.trimEnd('/') ?: error("pass -PpublicUrl=<https prefix> or set albumPublicUrl in local.properties")
        check(publicUrl.startsWith("https://")) { "publicUrl must use https" }
        val endpoint = (findProperty("endpoint") as String?) ?: localSetting("albumEndpoint")
        val prefix = ((findProperty("prefix") as String?) ?: localSetting("albumPrefix") ?: "glasshome").trim('/')
        val root = file(source)
        check(root.isDirectory) { "not a folder: $root" }

        val magick = listOf("/opt/homebrew/bin/magick", "/usr/local/bin/magick", "/usr/bin/magick")
            .firstOrNull { File(it).canExecute() }
            ?: error("ImageMagick (magick) is what resizes the photos")
        val aws = listOf("/opt/homebrew/bin/aws", "/usr/local/bin/aws", "/usr/bin/aws")
            .firstOrNull { File(it).canExecute() }
            ?: error("the AWS CLI uploads the album")

        val staged = layout.buildDirectory.dir("cloud-album").get().asFile
        staged.deleteRecursively()
        staged.mkdirs()
        val albumFolders = root.listFiles().orEmpty().filter { it.isDirectory && !it.name.startsWith(".") }
            .sortedBy { it.name.lowercase() }
        check(albumFolders.isNotEmpty()) { "put each album in its own subfolder under $root" }

        val albums = albumFolders.map { albumFolder ->
            val id = albumFolder.name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
            check(id.isNotEmpty()) { "${albumFolder.name} does not make a usable album id" }
            val output = File(staged, id).apply { mkdirs() }
            val photos = albumFolder.listFiles().orEmpty()
                .filter { it.isFile && it.extension.lowercase() in setOf("jpg", "jpeg", "png", "heic", "webp", "bmp") }
                .sortedBy { it.name }
            check(photos.isNotEmpty()) { "no photos in ${albumFolder.name}" }
            val outputNames = photos.map { it.nameWithoutExtension + ".jpg" }
            check(outputNames.distinct().size == outputNames.size) { "duplicate photo names in ${albumFolder.name}" }

            val manifestPhotos = photos.map { photo ->
                val filename = photo.nameWithoutExtension + ".jpg"
                val destination = File(output, filename)
                check(
                    exec(
                        magick, photo.absolutePath,
                        "-auto-orient", "-resize", "3840x2160>", "-strip", "-quality", "92",
                        destination.absolutePath
                    ) == 0
                ) { "could not resize $photo" }
                val encoded = java.net.URLEncoder.encode(filename, "UTF-8").replace("+", "%20")
                mapOf(
                    "id" to filename,
                    "label" to photo.nameWithoutExtension,
                    "url" to "$publicUrl/$id/$encoded",
                    "bytes" to destination.length()
                )
            }
            mapOf("id" to id, "label" to albumFolder.name, "photos" to manifestPhotos)
        }
        check(albums.map { it["id"] }.distinct().size == albums.size) { "album folder names must have unique ids" }

        val manifest = File(staged, "manifest.json")
        manifest.writeText(groovy.json.JsonOutput.prettyPrint(groovy.json.JsonOutput.toJson(mapOf(
            "version" to 1,
            "albums" to albums
        ))))

        val upload = mutableListOf(aws, "s3", "sync", staged.absolutePath, "s3://$bucket/$prefix", "--only-show-errors")
        if (!endpoint.isNullOrBlank()) upload += listOf("--endpoint-url", endpoint)
        check(exec(*upload.toTypedArray()) == 0) { "album upload failed" }

        val remoteManifest = "$wallpaperDir/cloud/manifest.json"
        check(adb("shell", "mkdir", "-p", "$wallpaperDir/cloud") == 0) { "could not create the cloud album folder" }
        check(adb("push", manifest.absolutePath, remoteManifest) == 0) { "manifest push failed" }
        adb("shell", "chmod", "a+rwX", "$wallpaperDir/cloud")
        adb("shell", "chmod", "a+r", remoteManifest)
        logger.lifecycle("  ${albums.size} albums uploaded; only the manifest was pushed to the TV")
        logger.lifecycle("  the app keeps at most 200 MB of downloaded photos")
    }
}

tasks.register("tvScreenshot") {
    group = "tv"
    description = "Save what is on the TV to build/screen.png."
    dependsOn("tvConnect")

    doLast {
        val out = layout.buildDirectory.file("screen.png").get().asFile
        out.parentFile.mkdirs()
        out.outputStream().use { stream ->
            ProcessBuilder(adbExecutable, "-s", tvDevice, "exec-out", "screencap", "-p")
                .start().inputStream.copyTo(stream)
        }
        logger.lifecycle("saved $out")
    }
}

/** Applies a debloat list: bare package names are disabled (never uninstalled). */
tasks.register("tvDebloat") {
    group = "tv"
    description = "Disable the packages listed in -Pdebloat=<file>."
    dependsOn("tvConnect")

    doLast {
        val list = file((findProperty("debloat") as String?) ?: "examples/tcl-g10-google-tv/debloat.txt")
        check(list.exists()) { "no debloat list at $list" }
        val packages = list.readLines()
            .map { it.substringBefore('#').trim() }
            .filter { it.isNotEmpty() }
        logger.lifecycle("disabling ${packages.size} packages from ${list.name}")
        packages.forEach { adb("shell", "pm", "disable-user", "--user", "0", it) }
    }
}

/** Undoes [tvDebloat]. */
tasks.register("tvRestore") {
    group = "tv"
    description = "Re-enable the packages listed in -Pdebloat=<file>."
    dependsOn("tvConnect")

    doLast {
        val list = file((findProperty("debloat") as String?) ?: "examples/tcl-g10-google-tv/debloat.txt")
        check(list.exists()) { "no debloat list at $list" }
        val packages = list.readLines()
            .map { it.substringBefore('#').trim() }
            .filter { it.isNotEmpty() }
        logger.lifecycle("re-enabling ${packages.size} packages from ${list.name}")
        packages.forEach { adb("shell", "pm", "enable", it) }
    }
}
