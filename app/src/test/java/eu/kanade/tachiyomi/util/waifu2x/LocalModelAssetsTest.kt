package eu.kanade.tachiyomi.util.waifu2x

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.io.File
import java.security.MessageDigest

/**
 * MIKO — the on-device model weights must be byte-for-byte the official ncnn releases.
 *
 * `* text eol=lf` in .gitattributes once rewrote every CRLF byte pair inside these .bin files as
 * LF on commit. The damaged weights load without error but return NaN, which the native clamp
 * wrote as solid white: every on-device cover and page came out blank. The pins below are the
 * official files (nihui/realcugan-ncnn-vulkan 20220728, nihui/waifu2x-ncnn-vulkan 20250915,
 * xinntao/Real-ESRGAN v0.2.5.0). `realesrgan-models/v3-general/x4.bin` has no known source and is
 * not loaded by any code path, so it isn't pinned.
 */
class LocalModelAssetsTest {

    // Unit tests run with the module directory (app/) as the working directory.
    private val assets = File("src/main/assets")

    private fun sha256(file: File): String =
        MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }

    @Test
    fun `bundled model weights match the official releases`() {
        val mismatches = officialWeights.mapNotNull { (path, expected) ->
            val file = File(assets, path)
            when {
                !file.isFile -> "$path: missing"
                sha256(file) != expected -> "$path: damaged (size ${file.length()})"
                else -> null
            }
        }
        mismatches.shouldBeEmpty()
    }

    @Test
    fun `every bundled weight file is pinned`() {
        val bundled = assets.walkTopDown()
            .filter { it.isFile && it.extension == "bin" }
            .map { it.relativeTo(assets).invariantSeparatorsPath }
            .filterNot { it == "realesrgan-models/v3-general/x4.bin" }
            .toSet()
        bundled shouldBe officialWeights.keys
    }

    @Test
    fun `git keeps the weights as binary`() {
        // Not a substitute for the hashes above, but it names the cause when they fail.
        val attributes = File("../.gitattributes").readLines().map { it.trim() }
        attributes.contains("*.bin binary") shouldBe true
    }

    private val officialWeights = mapOf(
        "realcugan-models/up2x-conservative.bin" to
            "91c72c136e7ff8556323d4449c5ceeff22d9829bf8463a01137cadb8d59b84a0",
        "realcugan-models/up2x-denoise1x.bin" to
            "09373c4fddfd2a57fb4af5e516eba1b4c9caa132fd52ffd01bcaefee543bf7f6",
        "realcugan-models/up2x-denoise2x.bin" to
            "47427a52badebfbd7bb6db97196a2844c553f7f2bb93c9527b26347bea0430e7",
        "realcugan-models/up2x-denoise3x.bin" to
            "610ebae63f388fe6f39615cc5f4eaeb038d5aa6ba8b299ba3b989f7f7a1a280a",
        "realcugan-models/up2x-no-denoise.bin" to
            "7f135a712830b16678cb8247b9517308c5f3858fca9b10e1c3ad5ef6e261de0c",
        "realcugan-models/up3x-conservative.bin" to
            "8321c450efedcd94192196b03ddec19c2a023a5637df7208d49e9e0461560dff",
        "realcugan-models/up3x-denoise3x.bin" to
            "fdb269034f7d6bf59be8fe1c03c43a75671af464e045a13870b24b649d64f1f6",
        "realcugan-models/up3x-no-denoise.bin" to
            "e22e8e647b20eb0067cc46b9cf83bcb0893b2e77e83beaee0bedecf4c735f716",
        "realcugan-models/up4x-conservative.bin" to
            "1ffde324bf3444adade3e70ff4ff4eac7a4bfbf4c01b5aab4563a89e5cec16da",
        "realcugan-models/up4x-denoise3x.bin" to
            "1fe05d6066901d354bbbc0cb53fba6588ef7637e1ec9c3bce7546900484d0b35",
        "realcugan-models/up4x-no-denoise.bin" to
            "aa3d9bda3f46bb48f709d874ccaf67877e94a2fd6cedca7dac5ccb3bf714e066",
        "realcugan-pro-models/up2x-conservative.bin" to
            "087b4f1836a084f432752503c9e12246a4f8446cfa2c5c919fcf490961b5b4f1",
        "realcugan-pro-models/up2x-denoise3x.bin" to
            "815fe3bf3f14f010f4f7a26ab6d2c47330d80c789720639088ccfaf013cec651",
        "realcugan-pro-models/up2x-no-denoise.bin" to
            "d99abb3266d08b04aadd6008b8855eee06b78055f202c7b93fbf34ab8365cbc9",
        "realcugan-pro-models/up3x-conservative.bin" to
            "bda924012738fd82b13e5ef23feb051976be2803a0aba5651b7c4f99b5713436",
        "realcugan-pro-models/up3x-denoise3x.bin" to
            "01a32b0fbba96a60e7e83fbe351a1231f40a43fa9247f9695d7e0633d2f3a938",
        "realcugan-pro-models/up3x-no-denoise.bin" to
            "2f767e54d25fe4a9a8927783ecff36151504299c833cde85445b1986bbb44800",
        "realesrgan-models/anime/x4.bin" to
            "fe01c269cfd10cdef8e018ab66ebe750cf79c7af4d1f9c16c737e1295229bacc",
        "realesrgan-models/v3-anime/x2.bin" to
            "548a36f9c3f4ab8da56cd3b13badf23968bee207b396dad14d04b830e5f2ab2d",
        "realesrgan-models/v3-anime/x3.bin" to
            "548a36f9c3f4ab8da56cd3b13badf23968bee207b396dad14d04b830e5f2ab2d",
        "realesrgan-models/v3-anime/x4.bin" to
            "548a36f9c3f4ab8da56cd3b13badf23968bee207b396dad14d04b830e5f2ab2d",
        "waifu2x-models/noise0_model.bin" to
            "b15c356a36bcbf6fb8c2f1404ca016fd917d4e45426bcf41f7a3867022fdd7b0",
        "waifu2x-models/noise0_scale2.0x_model.bin" to
            "5329a9375c9cfb64a60a2903fd8ae6e2851d9b069556bf025dbab9d0216fb27c",
        "waifu2x-models/noise1_model.bin" to
            "3407cb87c2503cbd69f8a6703b31bc4949a72080a3e1b1e536dba8bdbfad934f",
        "waifu2x-models/noise1_scale2.0x_model.bin" to
            "862c0e40f3df956ff57bd4d168c85dea5d375b614077fdddd3ac8cfdb9a686da",
        "waifu2x-models/noise2_model.bin" to
            "b45d5febeb56166b7aff055cb0fbb87647dae528968f97d838dfd7ce0b7117f4",
        "waifu2x-models/noise2_scale2.0x_model.bin" to
            "5c836e6ae022636cdd5590fbb66dbca2a5fc20bbf8e628884c3612ef72d51858",
        "waifu2x-models/noise3_model.bin" to
            "cd3d2440673d28d7a20aa6428a2a79e1c5e733f21de0a66785958f98d6994926",
        "waifu2x-models/noise3_scale2.0x_model.bin" to
            "f42c18610fecb14a40f75cca9b9276a6889689d5937a4f75f0c2b21bde7e49ed",
        "waifu2x-models-nose/up2x-no-denoise.bin" to
            "2b6f4db8fdc04336ac68ba954b4cd3b280beb5e7b6b0bcd97f769accc512cf4a",
        "waifu2x-models/scale2.0x_model.bin" to
            "d82ed30207fd07e1c16726a9ca838ce44e6e25a105b0278c7ca681516ee0e18e",
        "waifu2x-models-upconv7/noise0_scale2.0x_model.bin" to
            "e1d2c4d91be98e72c0d48d08626cbe7d879aa2b80f740133dcc0d860eabb4189",
        "waifu2x-models-upconv7/noise1_scale2.0x_model.bin" to
            "536fd7070b023463d30bd105f675acf301760dce539f2fb974bd06906045514f",
        "waifu2x-models-upconv7/noise2_scale2.0x_model.bin" to
            "435f9082425c4520d3586757411ac409b1d67e428ed37ec571feb06f823e245e",
        "waifu2x-models-upconv7/noise3_scale2.0x_model.bin" to
            "3e783a9117d4564fbd0cc376375b29d7eb05bd2e457f748898e82eefb1ace2f1",
        "waifu2x-models-upconv7/scale2.0x_model.bin" to
            "27d880903ff81390a3b4a900b67af3381c465279e34297546c9a58781855f7ef",
    )
}
