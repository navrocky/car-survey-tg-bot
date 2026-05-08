package telegram

import platform.posix.access
import platform.posix.F_OK
import util.env

private val knownCaBundlePaths = listOf(
    "/etc/ssl/certs/ca-certificates.crt",  // Debian, Ubuntu, Arch
    "/etc/pki/tls/certs/ca-bundle.crt",    // RHEL, CentOS, Fedora
    "/etc/ssl/ca-bundle.pem",              // openSUSE, SLES
    "/etc/ssl/cert.pem",                   // Alpine, macOS (Homebrew)
    "/usr/local/etc/openssl/cert.pem",     // macOS Homebrew OpenSSL
    "/usr/local/share/certs/ca-root-nss.crt", // FreeBSD
    "/etc/pki/ca-trust/extracted/pem/tls-ca-bundle.pem", // Fedora (newer)
)

fun detectCaBundlePath(): String? {
    // curl also respects CURL_CA_BUNDLE env var - honour it if set
    env("CURL_CA_BUNDLE")?.takeIf { it.isNotEmpty() }?.let { return it }

    return knownCaBundlePaths.firstOrNull { path ->
        access(path, F_OK) == 0
    }
}
