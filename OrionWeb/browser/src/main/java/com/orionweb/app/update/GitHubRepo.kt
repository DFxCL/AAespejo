package com.orionweb.app.update

import com.orionweb.app.BuildConfig
import java.net.URI

/**
 * Dónde publica OrionWeb sus versiones: las releases del repositorio DFxCL/AAespejo cuyo tag empieza por [TAG_PREFIX]
 * (el mismo repositorio publica también otra app, que no cuenta). El nombre del paquete no cambia.
 */
object GitHubRepo {
    private const val OWNER = "DFxCL"
    private const val REPO = "AAespejo"

    /** Los tags de OrionWeb son orionweb-<versión>, por ejemplo orionweb-1.0.7. */
    const val TAG_PREFIX = "orionweb-"

    /** Página del proyecto. */
    fun pageUrl(): String = "https://github.com/$OWNER/$REPO"

    /** Cómo se presenta la app a los servicios que lo piden (Radio Browser, LRCLIB, Apple). */
    fun userAgent(): String = "OrionWeb/${BuildConfig.VERSION_NAME} (${pageUrl()})"

    /** API de GitHub: las últimas releases del repositorio (hay que filtrar por [TAG_PREFIX]). */
    fun releasesApiUrl(): String = "https://api.github.com/repos/$OWNER/$REPO/releases?per_page=30"

    /** Página de las releases. */
    fun releasesPageUrl(): String = "${pageUrl()}/releases"

    /**
     * Dirección de un APK de las releases del repositorio (browser_download_url de GitHub), leída como dirección y no como
     * texto: https, github.com, sin puerto ni credenciales, ruta /DFxCL/AAespejo/releases/download/… sin "." ni ".."
     * (tampoco escritos %2e). Mayúsculas y minúsculas no cuentan.
     */
    fun isOfficialReleaseUrl(url: String): Boolean {
        val uri = try {
            URI(url)
        } catch (_: Exception) {
            return false
        }
        if (!"https".equals(uri.scheme, ignoreCase = true) || !"github.com".equals(uri.host, ignoreCase = true)) return false
        if (uri.port != -1 || uri.userInfo != null) return false
        val written = uri.rawPath?.split('/') ?: return false
        val decoded = uri.path?.split('/') ?: return false
        return written.size > 5 &&
            written[0].isEmpty() &&
            written[1].equals(OWNER, ignoreCase = true) &&
            written[2].equals(REPO, ignoreCase = true) &&
            written[3] == "releases" &&
            written[4] == "download" &&
            decoded.none { it == "." || it == ".." }
    }
}
