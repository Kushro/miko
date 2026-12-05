// MIKO --> Link: pairing codes (expiry, single use, attempts, growing lockout) and session tokens.
package tachiyomi.link.internal

import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import tachiyomi.link.LinkApiException
import tachiyomi.link.LinkPairingCode
import tachiyomi.link.LinkServerConfig
import tachiyomi.link.api.ErrorResponse
import tachiyomi.link.api.LinkErrorCode
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/** Session tokens: 256 random bits, base64url; only their SHA-256 hex is stored. */
internal object LinkTokens {

    private val random = SecureRandom()

    fun newToken(): String {
        val bytes = ByteArray(32)
        random.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun hash(token: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    }

    /** A plausible token: base64url of 32 bytes. Anything else is refused before hashing. */
    fun isWellFormed(token: String): Boolean =
        token.length == 43 && token.all { it.isLetterOrDigit() || it == '-' || it == '_' }

    fun newCode(): String = "%06d".format(random.nextInt(1_000_000))

    fun newDeviceId(): String {
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }
}

/**
 * The pairing state of one server run. All transitions are synchronized: `POST /pair` calls are
 * rare and short, and the phone opens/closes pairing from the main thread.
 */
internal class PairingGate(
    private val config: LinkServerConfig,
    private val clock: () -> Long,
    private val newCode: () -> String = LinkTokens::newCode,
) {
    private val lock = Any()
    private val _code = MutableStateFlow<LinkPairingCode?>(null)
    val code: StateFlow<LinkPairingCode?> = _code.asStateFlow()

    private var failedAttempts = 0
    private var lockouts = 0
    private var lockedUntil = 0L

    // MIKO --> Link fix round: the phone shows the lockout (epoch ms; null when not locked).
    private val lockedUntilState = MutableStateFlow<Long?>(null)

    /**
     * End of the current lockout, or null. Cleared on the next [open] or [consume] after it ends,
     * so readers compare it with the clock instead of waiting for it to turn null.
     */
    val lockedUntilFlow: StateFlow<Long?> = lockedUntilState.asStateFlow()

    private fun clearEndedLockout(now: Long) {
        if (lockedUntilState.value != null && now >= lockedUntil) lockedUntilState.value = null
    }
    // MIKO <--

    /** Clears attempts and lockouts: a new server run starts from scratch. */
    fun resetRun() = synchronized(lock) {
        _code.value = null
        failedAttempts = 0
        lockouts = 0
        lockedUntil = 0L
        lockedUntilState.value = null
    }

    fun open(): LinkPairingCode = synchronized(lock) {
        val now = clock()
        clearEndedLockout(now)
        val code = LinkPairingCode(newCode(), now + config.codeExpirySeconds * 1000L)
        _code.value = code
        code
    }

    fun close() = synchronized(lock) {
        _code.value = null
    }

    /**
     * Checks [attempt]; returns normally when it is the current code (which is consumed), or
     * throws the api.md error otherwise.
     */
    fun consume(attempt: String) = synchronized(lock) {
        val now = clock()
        clearEndedLockout(now)
        if (now < lockedUntil) {
            throw pairingError(
                HttpStatusCode.Locked,
                LinkErrorCode.PAIRING_LOCKED,
                "Pairing is locked",
                retryAfterSeconds = secondsUntil(lockedUntil, now),
            )
        }
        val current = _code.value
            ?: throw pairingError(HttpStatusCode.Locked, LinkErrorCode.PAIRING_CLOSED, "Pairing is closed")
        if (now >= current.expiresAt) {
            // An expired code can never succeed, so it does not cost an attempt.
            throw pairingError(
                HttpStatusCode.Unauthorized,
                LinkErrorCode.INVALID_CODE,
                "The code has expired",
                attemptsLeft = config.maxAttempts - failedAttempts,
            )
        }
        val matches = MessageDigest.isEqual(
            attempt.toByteArray(Charsets.UTF_8),
            current.code.toByteArray(Charsets.UTF_8),
        )
        if (matches) {
            _code.value = null
            failedAttempts = 0
            return@synchronized
        }
        failedAttempts++
        if (failedAttempts >= config.maxAttempts) {
            val seconds = config.lockoutSeconds.toLong() shl lockouts.coerceAtMost(MAX_DOUBLINGS)
            lockouts++
            failedAttempts = 0
            lockedUntil = now + seconds * 1000L
            lockedUntilState.value = lockedUntil
            throw pairingError(
                HttpStatusCode.TooManyRequests,
                LinkErrorCode.TOO_MANY_ATTEMPTS,
                "Too many wrong codes",
                retryAfterSeconds = seconds.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
            )
        }
        throw pairingError(
            HttpStatusCode.Unauthorized,
            LinkErrorCode.INVALID_CODE,
            "Wrong code",
            attemptsLeft = config.maxAttempts - failedAttempts,
        )
    }

    private fun secondsUntil(until: Long, now: Long): Int =
        ((until - now + 999) / 1000).coerceIn(1, Int.MAX_VALUE.toLong()).toInt()

    private fun pairingError(
        status: HttpStatusCode,
        code: LinkErrorCode,
        message: String,
        retryAfterSeconds: Int? = null,
        attemptsLeft: Int? = null,
    ) = LinkApiException(
        status.value,
        ErrorResponse(
            error = code,
            message = message,
            retryAfterSeconds = retryAfterSeconds,
            attemptsLeft = attemptsLeft,
        ),
    )

    private companion object {
        /** 2^20 × the base lockout is already weeks; stop doubling there to avoid overflow. */
        const val MAX_DOUBLINGS = 20
    }
}
// MIKO <--
