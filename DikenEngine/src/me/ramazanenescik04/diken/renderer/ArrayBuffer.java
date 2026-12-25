package me.ramazanenescik04.diken.renderer;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.Arrays;

import me.ramazanenescik04.diken.DikenEngine;

public class ArrayBuffer {
	public final int[] localArray;
	public final int size;

	/** Sadece convertDirectIntBuffer() ilk çağrıldığında oluşturulur (LWJGL yolu). */
	private IntBuffer nativeBuffer;

	public ArrayBuffer(int size) {
		this.size = size;
		this.localArray = new int[size];
	}

	/** Verilen dizinin KOPYASINI alır. Kopyalamadan sarmak için {@link #wrap(int[])} kullan. */
	public ArrayBuffer(int[] copy) {
		if (copy == null) {
			throw new NullPointerException();
		}
		this.size = copy.length;
		this.localArray = Arrays.copyOf(copy, copy.length);
	}

	private ArrayBuffer(int[] shared, boolean wrap) {
		this.size = shared.length;
		this.localArray = shared;
	}

	/** Diziyi kopyalamadan sarar: ArrayBuffer ile dizi aynı belleği paylaşır. */
	public static ArrayBuffer wrap(int[] pixels) {
		if (pixels == null) {
			throw new NullPointerException();
		}
		return new ArrayBuffer(pixels, true);
	}

	/** Diziyi kopyalayarak yeni bir ArrayBuffer üretir. */
	public static ArrayBuffer copyOf(int[] pixels) {
		return new ArrayBuffer(pixels);
	}

	public void put(ArrayBuffer copy) {
		if (copy == null || copy.localArray == null || copy.localArray == this.localArray) {
			return;
		}
		int copySize = Math.min(this.localArray.length, copy.localArray.length);
		System.arraycopy(copy.localArray, 0, this.localArray, 0, copySize);
	}

	public void put(int index, int color) {
		set(index, color);
	}

	public void set(int index, int color) {
		localArray[index] = color;
	}

	public int get(int index) {
		return localArray[index];
	}

	public void fill(int color) {
		Arrays.fill(localArray, color);
	}

	public IntBuffer convertDirectIntBuffer() {
		if (nativeBuffer == null) {
			nativeBuffer = createNativeBuffer(size);
		}
		nativeBuffer.clear();
		nativeBuffer.put(localArray);
		nativeBuffer.flip();
		return nativeBuffer;
	}

	public int size() {
		return size;
	}

	public int[] array() {
		return localArray;
	}

	private static IntBuffer createNativeBuffer(int size) {
		if (DikenEngine.isWeb()) {
			return ByteBuffer.allocate(size * 4).order(ByteOrder.nativeOrder()).asIntBuffer();
		}
		return ByteBuffer.allocateDirect(size * 4).order(ByteOrder.nativeOrder()).asIntBuffer();
	}
}