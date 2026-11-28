package me.ramazanenescik04.diken.resource;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/** Serializable cursor image data; platform backends create the native cursor. */
public class CursorResource implements IResource {
	private static final long serialVersionUID = 1L;
	public Bitmap cursorBitmap;

	public CursorResource() {
		cursorBitmap = IOResource.missingTexture;
	}

	@Override
	public void saveResource(DataOutputStream out) throws IOException {
		byte[] array = cursorBitmap.toBytes("png");
		out.writeInt(array.length);
		out.write(array);
	}

	@Override
	public void loadResource(DataInputStream in) throws IOException {
		int length = in.readInt();
		byte[] image = new byte[length];
		in.readFully(image);
		cursorBitmap = Bitmap.fromBytes(image);
	}

	@Override
	public EnumResource getResourceType() {
		return EnumResource.CURSOR;
	}

	@Override
	public IResource clone() {
		CursorResource cloned = new CursorResource();
		cloned.cursorBitmap = cursorBitmap;
		return cloned;
	}
}
