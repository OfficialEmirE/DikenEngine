package me.ramazanenescik04.diken.gui;

import java.io.*;
import java.util.*;
import java.util.stream.Collectors;

import org.json.*;

import me.ramazanenescik04.diken.DikenEngine;
import me.ramazanenescik04.diken.resource.Bitmap;
import me.ramazanenescik04.diken.resource.EnumResource;
import me.ramazanenescik04.diken.resource.IOResource;
import me.ramazanenescik04.diken.resource.IResource;

/**
 * Represents a bitmap font within DikenEngine.
 * <p>
 * Her karakter bir {@link Bitmap}'e dönüştürülür ve harfe göre map'te tutulur.
 * Font'lar statik registry üzerinden isimle ya da index ile alınabilir.
 * </p>
 */
public class UniFont implements IResource {
    private static final long serialVersionUID = 1L;

    // -------------------------------------------------------------------------
    // Static registry
    // -------------------------------------------------------------------------

    private static final List<UniFont> registry = new ArrayList<>();

    private static final Bitmap MISSING_CHAR = buildMissingChar();

    // -------------------------------------------------------------------------
    // Instance fields
    // -------------------------------------------------------------------------

    /** Engine içindeki kısa tanımlayıcı isim (ör. "Arial.14"). */
    String name;

    /** Okunabilir meta isim (ör. "Arial-tr_TR"). */
    String displayName;

    /** Karakter → Bitmap haritası. */
    final Map<Character, Bitmap> charBitmaps = new HashMap<>();

    // IResource için null olmamalı
    public UniFont() {}
    
    public UniFont(UniFont uniFont) {
		this.name = uniFont.name;
		this.displayName = uniFont.displayName;
		
		for (var entry : uniFont.charBitmaps.entrySet()) {
			this.charBitmaps.put(entry.getKey(), entry.getValue().clone());
		}
   	}

	public static UniFont loadFromResources(String fontName) {
		UniFont font = new UniFont();
		font.name = fontName;
		Bitmap sheet = (Bitmap) IOResource.loadResource(
				UniFont.class.getResourceAsStream("/fonts/" + fontName + "/font_bitmap.png"), EnumResource.IMAGE);
		JSONObject meta = readJson(UniFont.class.getResourceAsStream("/fonts/" + fontName + "/font_data.json"));
		font.displayName = meta.getString("font_name") + "-" + meta.getString("author");
		JSONArray chars = meta.getJSONArray("chars");
		for (int i = 0; i < chars.length(); i++) {
			JSONObject entry = chars.getJSONObject(i);
			char ch = entry.getString("char").charAt(0);
			int width = entry.getInt("width"), height = entry.getInt("height");
			int sx = entry.getInt("x"), sy = entry.getInt("y");
			Bitmap glyph = new Bitmap(width, height);
			if (sx >= 0 && sy >= 0) {
				for (int x = 0; x < width; x++) for (int y = 0; y < height; y++) {
					glyph.setPixel(x, y, sheet.pixels.get((sx + x) + (sy + y) * sheet.w));
				}
			}
			font.charBitmaps.put(ch, glyph);
		}
		register(font);
		return font;
	}


    // =========================================================================
    // Registry yönetimi
    // =========================================================================

    static void register(UniFont font) {
        registry.add(font);
        DikenEngine.log("Loaded Font: " + font.name);
    }

    /**
     * @param name font'un kısa adı
     * @return font ya da {@code null}
     */
    public static UniFont getFont(String name) {
        return registry.stream()
                .filter(f -> f.name.equals(name))
                .findFirst()
                .orElse(null);
    }

    /**
     * @param index registry sırası
     * @return font ya da {@code null} (sınır dışı erişimde crash vermez)
     */
    public static UniFont getFont(int index) {
        if (index < 0 || index >= registry.size()) return null;
        return registry.get(index);
    }

    /**
     * @param name kaldırılacak font adı
     * @return başarılıysa {@code true}
     */
    public static boolean removeFont(String name) {
        return registry.removeIf(f -> f.name.equals(name));
    }

    /** Registry'deki toplam font sayısı. */
    public static int registrySize() {
        return registry.size();
    }

    // =========================================================================
    // Karakter & Bitmap yardımcıları
    // =========================================================================

    /**
     * Verilen metni karakter bitmap'lerine böler.
     *
     * @param text metin
     * @param font kullanılacak font (null ise hepsi missing-char döner)
     * @return bitmap dizisi
     */
    public static Bitmap[] getBitmapChars(String text, UniFont font) {
        Bitmap[] result = new Bitmap[text.length()];
        for (int i = 0; i < text.length(); i++) {
            result[i] = getBitmapChar(text.charAt(i), font);
        }
        return result;
    }

    /**
     * Tek bir karakter için bitmap döner.
     *
     * @param ch   karakter
     * @param font kullanılacak font (null ise missing-char döner)
     * @return bitmap
     */
    public static Bitmap getBitmapChar(char ch, UniFont font) {
        if (font == null) return MISSING_CHAR;
        return font.charBitmaps.getOrDefault(ch, MISSING_CHAR);
    }

    /** Font'un belirtilen karakteri içerip içermediğini döner. */
    public boolean hasChar(char ch) {
        return charBitmaps.containsKey(ch);
    }

    /** Font'taki toplam karakter sayısı. */
    public int charCount() {
        return charBitmaps.size();
    }

    // =========================================================================
    // Getters / Setters
    // =========================================================================

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }

    /**
     * Karakter bitmap haritasının salt okunur görünümü.
     * Direkt değişiklik yapılması önerilmez; bunun yerine {@link #putChar} kullanın.
     */
    public Map<Character, Bitmap> getCharBitmaps() {
        return Collections.unmodifiableMap(charBitmaps);
    }

    /** Haritaya manuel olarak bir karakter bitmap'i ekler. */
    public void putChar(char ch, Bitmap bitmap) {
        charBitmaps.put(ch, bitmap);
    }

    /** Haritadan bir karakter bitmap'ini kaldırır. */
    public void removeChar(char ch) {
        charBitmaps.remove(ch);
    }

    // =========================================================================
    // IResource
    // =========================================================================

    @Override
    public EnumResource getResourceType() {
        return EnumResource.FONT;
    }
    
    @Override
    public void saveResource(DataOutputStream out) throws IOException {
        out.writeUTF(name);
        out.writeUTF(displayName);
        out.writeInt(charBitmaps.size());
 
        for (Map.Entry<Character, Bitmap> entry : charBitmaps.entrySet()) {
            byte[] data = entry.getValue().toBytes("png");
            out.writeChar(entry.getKey());
            out.writeInt(data.length);
            out.write(data);
        }
    }

	@Override
	public void loadResource(DataInputStream in) throws IOException {
        name        = in.readUTF();
        displayName = in.readUTF();
 
        int charCount = in.readInt();
        charBitmaps.clear();
 
        for (int i = 0; i < charCount; i++) {
            char   ch   = in.readChar();
            byte[] data = new byte[in.readInt()];
            in.readFully(data);
            charBitmaps.put(ch, Bitmap.fromBytes(data));
        }
    }
	
	@Override
	public UniFont clone() {
		return new UniFont(this);
	}

    // =========================================================================
    // Private yardımcılar
    // =========================================================================


    private static Bitmap buildMissingChar() {
        Bitmap bmp = new Bitmap(6, 8);
        bmp.box(1, 0, 4, 7, 0xffffffff);
        return bmp;
    }

    private static JSONObject readJson(InputStream stream) {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream))) {
            String json = reader.lines().collect(Collectors.joining());
            return new JSONObject(json);
        } catch (IOException e) {
            throw new UncheckedIOException("Font JSON okunamadı", e);
        }
    }
}
