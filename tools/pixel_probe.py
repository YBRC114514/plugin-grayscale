"""Minimal PNG reader used to verify screenshot pixels without extra dependencies."""

import struct
import sys
import zlib


def read_png(path):
    data = open(path, "rb").read()
    assert data[:8] == b"\x89PNG\r\n\x1a\n", "not a png"
    pos = 8
    idat = b""
    width = height = depth = color_type = None
    while pos < len(data):
        length = struct.unpack(">I", data[pos:pos + 4])[0]
        chunk_type = data[pos + 4:pos + 8]
        payload = data[pos + 8:pos + 8 + length]
        pos += 12 + length
        if chunk_type == b"IHDR":
            width, height, depth, color_type, _, _, _ = struct.unpack(">IIBBBBB", payload)
        elif chunk_type == b"IDAT":
            idat += payload
        elif chunk_type == b"IEND":
            break

    raw = zlib.decompress(idat)
    channels = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[color_type]
    stride = width * channels
    pixels = bytearray()
    previous = bytearray(stride)
    offset = 0
    for _ in range(height):
        filter_type = raw[offset]
        offset += 1
        line = bytearray(raw[offset:offset + stride])
        offset += stride
        if filter_type == 1:
            for i in range(channels, stride):
                line[i] = (line[i] + line[i - channels]) & 255
        elif filter_type == 2:
            for i in range(stride):
                line[i] = (line[i] + previous[i]) & 255
        elif filter_type == 3:
            for i in range(stride):
                left = line[i - channels] if i >= channels else 0
                line[i] = (line[i] + ((left + previous[i]) >> 1)) & 255
        elif filter_type == 4:
            for i in range(stride):
                left = line[i - channels] if i >= channels else 0
                up = previous[i]
                up_left = previous[i - channels] if i >= channels else 0
                p = left + up - up_left
                pa, pb, pc = abs(p - left), abs(p - up), abs(p - up_left)
                predictor = left if (pa <= pb and pa <= pc) else (up if pb <= pc else up_left)
                line[i] = (line[i] + predictor) & 255
        pixels += line
        previous = line

    return width, height, channels, pixels


def sample(path, x, y):
    width, height, channels, pixels = read_png(path)
    index = (y * width + x) * channels
    r, g, b = pixels[index], pixels[index + 1], pixels[index + 2]
    return r, g, b


def saturation(r, g, b):
    high, low = max(r, g, b), min(r, g, b)
    return 0 if high == 0 else round((high - low) / high, 3)


if __name__ == "__main__":
    path = sys.argv[1]
    width, height, channels, _ = read_png(path)
    print(f"{path}: {width}x{height} channels={channels}")
    for point in [(46, 37), (30, 37), (60, 40), (720, 450)]:
        r, g, b = sample(path, *point)
        print(f"  ({point[0]},{point[1]}) -> rgb({r},{g},{b}) sat={saturation(r, g, b)}")
