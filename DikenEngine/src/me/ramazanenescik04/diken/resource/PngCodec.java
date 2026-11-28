package me.ramazanenescik04.diken.resource;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/** Small platform-neutral PNG codec for 8-bit non-interlaced images. */
final class PngCodec {
	private static final byte[] SIGNATURE = {(byte) 137, 80, 78, 71, 13, 10, 26, 10};

	private PngCodec() {}

	static byte[] encode(Bitmap bitmap) throws IOException {
		ByteArrayOutputStream compressed = new ByteArrayOutputStream();
		try (DataOutputStream pixels = new DataOutputStream(new DeflaterOutputStream(compressed))) {
			for (int y = 0; y < bitmap.h; y++) {
				pixels.writeByte(0);
				for (int x = 0; x < bitmap.w; x++) {
					int color = bitmap.getPixel(x, y);
					pixels.writeByte(color >>> 16);
					pixels.writeByte(color >>> 8);
					pixels.writeByte(color);
					pixels.writeByte(color >>> 24);
				}
			}
		}

		ByteArrayOutputStream output = new ByteArrayOutputStream();
		output.write(SIGNATURE);
		ByteArrayOutputStream header = new ByteArrayOutputStream(13);
		try (DataOutputStream data = new DataOutputStream(header)) {
			data.writeInt(bitmap.w);
			data.writeInt(bitmap.h);
			data.writeByte(8);
			data.writeByte(6);
			data.writeByte(0);
			data.writeByte(0);
			data.writeByte(0);
		}
		writeChunk(output, "IHDR", header.toByteArray());
		writeChunk(output, "IDAT", compressed.toByteArray());
		writeChunk(output, "IEND", new byte[0]);
		return output.toByteArray();
	}

	static Bitmap decode(byte[] bytes) throws IOException {
		try (DataInputStream input = new DataInputStream(new ByteArrayInputStream(bytes))) {
			if (!Arrays.equals(input.readNBytes(SIGNATURE.length), SIGNATURE)) throw new IOException("Invalid PNG signature");
			int width = 0, height = 0, depth = 0, colorType = -1, interlace = 0;
			byte[] palette = null, transparency = null;
			ByteArrayOutputStream compressed = new ByteArrayOutputStream();
			boolean ended = false;
			while (!ended) {
				int length = input.readInt();
				if (length < 0 || length > bytes.length) throw new IOException("Invalid PNG chunk size");
				byte[] type = input.readNBytes(4);
				byte[] data = input.readNBytes(length);
				if (type.length != 4 || data.length != length) throw new IOException("Truncated PNG chunk");
				input.readInt();
				String name = new String(type, java.nio.charset.StandardCharsets.US_ASCII);
				switch (name) {
					case "IHDR" -> {
						try (DataInputStream header = new DataInputStream(new ByteArrayInputStream(data))) {
							width = header.readInt(); height = header.readInt(); depth = header.readUnsignedByte();
							colorType = header.readUnsignedByte(); header.readUnsignedByte(); header.readUnsignedByte(); interlace = header.readUnsignedByte();
						}
					}
					case "PLTE" -> palette = data;
					case "tRNS" -> transparency = data;
					case "IDAT" -> compressed.write(data);
					case "IEND" -> ended = true;
				}
			}
			if (width <= 0 || height <= 0 || depth != 8 || interlace != 0) throw new IOException("Unsupported PNG dimensions or format");
			int channels = switch (colorType) { case 0 -> 1; case 2 -> 3; case 3 -> 1; case 4 -> 2; case 6 -> 4; default -> 0; };
			if (channels == 0 || (colorType == 3 && palette == null)) throw new IOException("Unsupported PNG color type");
			int stride = Math.multiplyExact(width, channels);
			int[] argb = new int[Math.multiplyExact(width, height)];
			byte[] previous = new byte[stride], row = new byte[stride];
			try (DataInputStream raw = new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(compressed.toByteArray())))) {
				for (int y = 0; y < height; y++) {
					int filter = raw.readUnsignedByte();
					raw.readFully(row);
					unfilter(row, previous, channels, filter);
					for (int x = 0; x < width; x++) {
						int offset = x * channels;
						int r, g, b, a = 255;
						switch (colorType) {
							case 0 -> r = g = b = row[offset] & 255;
							case 2 -> { r = row[offset] & 255; g = row[offset + 1] & 255; b = row[offset + 2] & 255; }
							case 3 -> { int index = row[offset] & 255; int p = index * 3; if (p + 2 >= palette.length) throw new IOException("Invalid PNG palette index"); r = palette[p] & 255; g = palette[p + 1] & 255; b = palette[p + 2] & 255; if (transparency != null && index < transparency.length) a = transparency[index] & 255; }
							case 4 -> { r = g = b = row[offset] & 255; a = row[offset + 1] & 255; }
							default -> { r = row[offset] & 255; g = row[offset + 1] & 255; b = row[offset + 2] & 255; a = row[offset + 3] & 255; }
						}
						argb[y * width + x] = (a << 24) | (r << 16) | (g << 8) | b;
					}
					byte[] swap = previous; previous = row; row = swap;
				}
			}
			return new Bitmap(width, height, argb);
		}
	}

	private static void unfilter(byte[] row, byte[] previous, int bpp, int filter) throws IOException {
		for (int i = 0; i < row.length; i++) {
			int left = i >= bpp ? row[i - bpp] & 255 : 0;
			int up = previous[i] & 255;
			int upperLeft = i >= bpp ? previous[i - bpp] & 255 : 0;
			int value = row[i] & 255;
			switch (filter) {
				case 0 -> {}
				case 1 -> value += left;
				case 2 -> value += up;
				case 3 -> value += (left + up) / 2;
				case 4 -> value += paeth(left, up, upperLeft);
				default -> throw new IOException("Unsupported PNG filter");
			}
			row[i] = (byte) value;
		}
	}

	private static int paeth(int a, int b, int c) {
		int p = a + b - c;
		int pa = Math.abs(p - a), pb = Math.abs(p - b), pc = Math.abs(p - c);
		return pa <= pb && pa <= pc ? a : pb <= pc ? b : c;
	}

	private static void writeChunk(ByteArrayOutputStream output, String name, byte[] data) throws IOException {
		byte[] type = name.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
		try (DataOutputStream out = new DataOutputStream(output)) {
			out.writeInt(data.length);
			out.write(type);
			out.write(data);
			CRC32 crc = new CRC32();
			crc.update(type); crc.update(data);
			out.writeInt((int) crc.getValue());
		}
	}
}
