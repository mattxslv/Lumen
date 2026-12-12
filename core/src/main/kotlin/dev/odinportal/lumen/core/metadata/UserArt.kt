package dev.odinportal.lumen.core.metadata

import android.net.Uri
import java.io.File
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest

/**
 * Safe filesystem directory name for [gameId] under `files/art` or `files/user_art`.
 * Keeps the URL-encoded name when it fits safely below Linux/Android's 255-byte `NAME_MAX` limit
 * (100% backwards-compatible with existing folders), and falls back to a deterministic SHA-256
 * folder name (`h_<64-hex>`) for long shortcut/ROM IDs that would otherwise fail with `ENAMETOOLONG`.
 */
internal fun artDirName(gameId: String): String {
    val encoded = URLEncoder.encode(gameId, Charsets.UTF_8)
    if (encoded.toByteArray(Charsets.UTF_8).size <= MAX_ART_DIR_BYTES) return encoded
    val digest = MessageDigest.getInstance("SHA-256").digest(gameId.toByteArray(Charsets.UTF_8))
    return HASHED_DIR_PREFIX + digest.joinToString("") { "%02x".format(it) }
}

private const val MAX_ART_DIR_BYTES = 200
private const val HASHED_DIR_PREFIX = "h_"
private const val GAME_ID_FILE = ".game_id"

/** The pictures of a game the player can choose for it. [file] is the name its chosen picture is kept under. */
enum class ArtKind(val label: String, val derivative: Derivative, val file: String) {
    COVER("Cover", Derivative.COVER, "cover.webp"),
    TILE("Tile", Derivative.SQUARE, "square.webp"),
    BACKGROUND("Background", Derivative.HERO, "hero.webp"),
    LOGO("Logo", Derivative.LOGO, "logo.webp"),
}

/** One of SteamGridDB's pictures of a kind for a game (Game options > Artwork > Choose): [index] in Next art's order. */
data class ArtChoice(val index: Int, val url: String, val thumbUrl: String, val width: Int, val height: Int)

/**
 * The pictures the player chose, kept apart from the downloaded art (`files/art`): clearing the art cache or fetching a game
 * again never takes them away. One folder per game, a file per [ArtKind]; the file is the choice.
 */
class UserArtFiles(private val root: File) {
    fun dir(gameId: String): File = File(root, artDirName(gameId))

    /** Creates [dir] and records the raw [gameId] when the folder name had to be hashed. */
    fun ensureDir(gameId: String): File {
        val folder = dir(gameId)
        folder.mkdirs()
        if (folder.name.startsWith(HASHED_DIR_PREFIX)) {
            File(folder, GAME_ID_FILE).writeText(gameId, Charsets.UTF_8)
        }
        return folder
    }

    fun file(gameId: String, kind: ArtKind): File = File(dir(gameId), kind.file)

    /** [gameId]'s chosen pictures as file URIs ([uri]). */
    fun uris(gameId: String): Map<ArtKind, String> = ArtKind.entries.mapNotNull { kind ->
        file(gameId, kind).takeIf { it.isFile }?.let { kind to uri(it) }
    }.toMap()

    /** Every game with a chosen picture, and the kinds. */
    fun scan(): Map<String, Set<ArtKind>> {
        val games = root.listFiles()?.filter { it.isDirectory }.orEmpty()
        return games.mapNotNull { folder ->
            val kinds = ArtKind.entries.filter { File(folder, it.file).isFile }.toSet()
            if (kinds.isEmpty()) return@mapNotNull null
            val idFile = File(folder, GAME_ID_FILE)
            val gameId = if (idFile.isFile) {
                runCatching { idFile.readText(Charsets.UTF_8) }.getOrNull()?.takeIf { it.isNotEmpty() }
            } else {
                null
            } ?: URLDecoder.decode(folder.name, Charsets.UTF_8)
            gameId to kinds
        }.toMap()
    }

    /** [kind] (all of the game's when null) forgotten. */
    fun clear(gameId: String, kind: ArtKind? = null) {
        val folder = dir(gameId)
        if (kind == null) {
            folder.deleteRecursively()
        } else {
            file(gameId, kind).delete()
            if (kind == ArtKind.BACKGROUND) File(folder, BLUR).delete()
            if (ArtKind.entries.none { File(folder, it.file).isFile }) {
                folder.deleteRecursively()
            }
        }
    }

    companion object {
        const val BLUR = "hero_blur.webp"

        /**
         * [file]'s URI, marked with its content: another picture under the same name is another URI, so the screen shows it
         * at once (the same URI kept the old picture on screen: Next art seemed stuck). Reads the file.
         */
        private fun uri(file: File): String {
            val crc = java.util.zip.CRC32().apply { update(file.readBytes()) }.value
            return Uri.fromFile(file).buildUpon().appendQueryParameter("v", crc.toString(16)).build().toString()
        }

        /** The background's blurred copy, written with it: marked as the background's URI [heroUri] is. */
        fun blurUri(dir: File, heroUri: String): String =
            Uri.fromFile(File(dir, BLUR)).buildUpon().encodedQuery(Uri.parse(heroUri).encodedQuery).build().toString()
    }
}

/** [metadata] with the pictures the player chose in place of the downloaded ones; a game with none is as it was. */
fun GameMetadata.withUserArt(uris: Map<ArtKind, String>, blurUri: String?): GameMetadata {
    if (uris.isEmpty()) return this
    return copy(
        coverUri = uris[ArtKind.COVER] ?: coverUri,
        squareUri = uris[ArtKind.TILE] ?: squareUri,
        heroUri = uris[ArtKind.BACKGROUND] ?: heroUri,
        heroBlurUri = if (ArtKind.BACKGROUND in uris) blurUri ?: heroBlurUri else heroBlurUri,
        logoUri = uris[ArtKind.LOGO] ?: logoUri,
    )
}
