// MIKO — host test for app/src/main/cpp/tile_geometry.h (no ncnn, no Android).
// Not part of the Gradle build. Run from the repository root:
//
//   g++ -std=c++17 -Wall -Wextra -I app/src/main/cpp -o /tmp/tile_geometry_test app/src/test/cpp/tile_geometry_test.cpp
//   /tmp/tile_geometry_test
//
// The output sizes used below are the ones the bundled ncnn models really return, measured on
// the host with the official model files (see tile_geometry.h).

#include "tile_geometry.h"

#include <cmath>
#include <cstdio>
#include <limits>
#include <vector>

static int failures = 0;

#define CHECK(cond)                                                            \
  do {                                                                         \
    if (!(cond)) {                                                             \
      std::printf("FAIL %s:%d: %s\n", __FILE__, __LINE__, #cond);              \
      failures++;                                                              \
    }                                                                          \
  } while (0)

static void real_cugan_output_is_content_only() {
  // Phone log: in_tile 164x164, out_tile 256x256 for Real-CUGAN 2x, tile 128, prepadding 18.
  int in = miko::tile_input_size(128, 18, 1);
  CHECK(in == 164);
  int offset = -1;
  CHECK(miko::tile_source_offset(256, in, 128, 18, 2, offset));
  CHECK(offset == 0);
  // 3x (prepadding 14) and 4x (prepadding 19).
  CHECK(miko::tile_source_offset(384, miko::tile_input_size(128, 14, 1), 128, 14, 3, offset));
  CHECK(offset == 0);
  CHECK(miko::tile_source_offset(512, miko::tile_input_size(128, 19, 1), 128, 19, 4, offset));
  CHECK(offset == 0);
  // Edge tile of an 883 px wide cover: 883 - 6 * 128 = 115, rounded up to 116 (align 2): the
  // network returns 232 px and the first 230 are the content.
  CHECK(miko::tile_input_size(115, 18, 2) == 152);
  CHECK(miko::tile_source_offset(232, miko::tile_input_size(115, 18, 2), 115, 18, 2, offset));
  CHECK(offset == 0);
  // 3x rounds up to a multiple of 4: 75 -> 76, out 228 for 225 px of content.
  CHECK(miko::tile_input_size(75, 14, 4) == 76 + 28);
  CHECK(miko::tile_source_offset(228, miko::tile_input_size(75, 14, 4), 75, 14, 3, offset));
  CHECK(offset == 0);
}

static void real_esrgan_output_keeps_the_padding() {
  // animevideov3 x2, prepadding 10: in 148 -> out 296.
  int in = miko::tile_input_size(128, 10, 1);
  CHECK(in == 148);
  int offset = -1;
  CHECK(miko::tile_source_offset(296, in, 128, 10, 2, offset));
  CHECK(offset == 20);
  // x3 edge tile of 75 px: in 95 -> out 285.
  CHECK(miko::tile_source_offset(285, miko::tile_input_size(75, 10, 1), 75, 10, 3, offset));
  CHECK(offset == 30);
}

static void cunet_tiles_are_rounded_up() {
  // Without alignment an odd edge tile (75 px) came back 148 px wide instead of 150.
  int offset = -1;
  CHECK(!miko::tile_source_offset(148, miko::tile_input_size(75, 18, 1), 75, 18, 2, offset));
  // With align 2 the network sees 76 + 36 and returns 152; the first 150 px are the content.
  int in = miko::tile_input_size(75, 18, 2);
  CHECK(in == 112);
  CHECK(miko::tile_source_offset(152, in, 75, 18, 2, offset));
  CHECK(offset == 0);
  // Noise-only model: prepadding 28, multiple of 4.
  CHECK(miko::tile_input_size(21, 28, 4) == 24 + 56);
  CHECK(miko::tile_source_offset(24, miko::tile_input_size(21, 28, 4), 21, 28, 1, offset));
  CHECK(offset == 0);
}

static void trailing_border_covers_the_rounding() {
  CHECK(miko::trailing_border(18, 1) == 18);
  CHECK(miko::trailing_border(18, 2) == 19);
  CHECK(miko::trailing_border(28, 4) == 31);
  // The last tile never reads past the padded image: x + in_w <= w + prepadding + trailing.
  for (int align : {1, 2, 4}) {
    for (int w = 1; w <= 300; w++) {
      for (int tile : {64, 96, 128}) {
        for (int x = 0; x < w; x += tile) {
          int content = w - x < tile ? w - x : tile;
          int in_w = miko::tile_input_size(content, 18, align);
          CHECK(x + in_w <= w + 18 + miko::trailing_border(18, align));
        }
      }
    }
  }
}

static void nan_and_inf_are_caught() {
  std::vector<float> values(1000, 0.5f);
  CHECK(miko::all_finite(values.data(), values.size()));
  values[999] = std::numeric_limits<float>::quiet_NaN();
  CHECK(!miko::all_finite(values.data(), values.size()));
  values[999] = std::numeric_limits<float>::infinity();
  CHECK(!miko::all_finite(values.data(), values.size()));
  values[999] = -std::numeric_limits<float>::infinity();
  CHECK(!miko::all_finite(values.data(), values.size()));
  values[999] = std::numeric_limits<float>::max();
  CHECK(miko::all_finite(values.data(), values.size()));
  values[999] = -0.1049f; // Real-CUGAN undershoots 0 slightly; that is valid output
  CHECK(miko::all_finite(values.data(), values.size()));
}

int main() {
  real_cugan_output_is_content_only();
  real_esrgan_output_keeps_the_padding();
  cunet_tiles_are_rounded_up();
  trailing_border_covers_the_rounding();
  nan_and_inf_are_caught();
  if (failures == 0)
    std::printf("tile_geometry_test: all checks passed\n");
  return failures == 0 ? 0 : 1;
}
