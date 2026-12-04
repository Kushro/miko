// MIKO — tile geometry for Waifu2x::process, kept free of ncnn and Android so it can be
// compiled and tested on the host: app/src/test/cpp/tile_geometry_test.cpp (see the command
// at the top of that file).
//
// What each bundled network returns for an input tile of (content + 2 * prepadding) pixels,
// measured with the official ncnn models (docs/features/reader/en.md, "Blank on-device output"):
//   Real-CUGAN SE/Pro 2x/3x/4x, Nose, waifu2x upconv7  -> content * scale (padding cropped)
//   Real-ESRGAN animevideov3                          -> (content + 2 * prepadding) * scale
//   waifu2x cunet 2x                                   -> content * scale, but only for an even
//                                                         content size; odd sizes lose 2 px
//   waifu2x cunet noise-only (prepadding 28)           -> content, for a multiple of 4
// Real-CUGAN (and Nose) return the right size for any content, but the pixels are garbage
// unless the content is a multiple of 2 (2x, 4x) or 4 (3x); Real-CUGAN 4x also returns a
// residual that must be added to the nearest-upsampled input.
// So the copy offset depends on which of the two shapes came back, and these models need their
// tile content rounded up (`align`) with the surplus taken from the right/bottom border.

#ifndef MIKO_TILE_GEOMETRY_H
#define MIKO_TILE_GEOMETRY_H

#include <cstddef>
#include <cstdint>
#include <cstring>

namespace miko {

inline int align_up(int value, int align) {
  return align <= 1 ? value : (value + align - 1) / align * align;
}

// Network input size for a tile whose visible content is `content` pixels wide (or high).
inline int tile_input_size(int content, int prepadding, int align) {
  return align_up(content, align) + 2 * prepadding;
}

// Extra border the padded source image needs on the right/bottom so the last tile can be
// rounded up to `align` without reading past the edge.
inline int trailing_border(int prepadding, int align) {
  return prepadding + (align > 1 ? align - 1 : 0);
}

// Where the tile's content starts inside the network output, per axis. Returns false when the
// output is too small to hold `content * scale` pixels: the model and the tile settings do
// not match, and copying anyway would leave a transparent hole in the result.
inline bool tile_source_offset(int out_size, int in_size, int content, int prepadding,
                               int scale, int &offset) {
  if (out_size >= in_size * scale) {
    // The output still carries the (scaled) padding: skip it.
    offset = prepadding * scale;
    return true;
  }
  if (out_size >= content * scale) {
    // Padding already cropped by the network; any alignment surplus sits after the content.
    offset = 0;
    return true;
  }
  offset = 0;
  return false;
}

// True when no value is NaN or ±Inf. Checked on the bit pattern so it keeps working if the
// library is ever built with -ffast-math (which lets std::isfinite fold to true).
inline bool all_finite(const float *values, size_t count) {
  for (size_t i = 0; i < count; i++) {
    uint32_t bits;
    std::memcpy(&bits, &values[i], sizeof(bits));
    if ((bits & 0x7f800000u) == 0x7f800000u)
      return false;
  }
  return true;
}

} // namespace miko

#endif // MIKO_TILE_GEOMETRY_H
