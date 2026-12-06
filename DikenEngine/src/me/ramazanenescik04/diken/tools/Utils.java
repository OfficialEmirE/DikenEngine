package me.ramazanenescik04.diken.tools;

import java.awt.Desktop;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectOutputStream;
import java.io.PrintWriter;
import java.io.RandomAccessFile;
import java.io.StringWriter;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.GZIPInputStream;

import javax.swing.JFrame;

import org.json.JSONObject;

import me.ramazanenescik04.diken.DikenEngine;

/**
 * Represents the `Utils` type within the DikenEngine `tools` package.
 */
public class Utils {
	public static String[] readFileArray(File file) {
		if (!file.exists()) {
			return new String[] { "" };
		}

		try {
			Path filePath = file.toPath();
			List<String> list = Files.readAllLines(filePath);

			return list.toArray(new String[list.size()]);
		} catch (Exception e) {
			e.printStackTrace();
		}

		return new String[] { "" };
	}

	public static String readFile(File file) {
		String str = "";
		String[] array = readFileArray(file);

		for (int i = 0; i < array.length; i++) {
			str += array[i];
		}

		return str;
	}

	public static <T> void writeFileArray(File file, T[] array) {
		try {
			if (!file.exists()) {
				file.createNewFile();
			}

			ObjectOutputStream stream = new ObjectOutputStream(new FileOutputStream(file));
			for (T var : array) {
				if (var instanceof java.io.Serializable) {
					stream.writeObject(var);
				} else {
					stream.writeUTF(var.toString());
				}
			}
			stream.close();
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	public static String[] getStackTraceStringArray(Throwable _throw) {
		StringWriter writer = new StringWriter();
		_throw.printStackTrace(new PrintWriter(writer));

		return writer.toString().lines().toArray(String[]::new);
	}

	public static String getStackTraceString(Throwable _throw) {
		StringWriter writer = new StringWriter();
		_throw.printStackTrace(new PrintWriter(writer));

		return writer.toString();
	}

	public static long timeToLong(int... time) {
		if (time.length == 0) {
			return 0;
		}

		long total = 0;
		int multiplier = 1;

		for (int i = time.length - 1; i >= 0; i--) {
			total += time[i] * multiplier;
			multiplier *= 60;
		}

		return total * 1000; // Convert to milliseconds
	}

	public static int toProccesBarValue(long currentValue, long maxValue, int width) {
		if (maxValue <= 0) {
			return 0;
		}

		double percentage = (double) currentValue / maxValue;
		return (int) (percentage * width);
	}

	public static String getWebData(String uri) {
	    if (DikenEngine.isWeb()) {
	        return WebBridge.fetchText(uri);
	    }

	    HttpClient client = HttpClient.newHttpClient();
	    HttpRequest request = HttpRequest.newBuilder()
	            .uri(URI.create(uri))
	            .GET()
	            .build();

	    try {
	        return client.send(request, HttpResponse.BodyHandlers.ofString()).body();
	    } catch (Exception e) {
	        e.printStackTrace();
	        return """
	                {
	                    "status": "error",
	                    "message": "%s"
	                }
	                """.formatted(e.getMessage());
	    }
	}

	public static InputStream getWebDataToIS(String uri) {
	    if (DikenEngine.isWeb()) {
	        return WebBridge.fetchStream(uri);
	    }

	    HttpClient client = HttpClient.newHttpClient();
	    HttpRequest request = HttpRequest.newBuilder()
	            .uri(URI.create(uri))
	            .GET()
	            .build();

	    try {
	        return client.send(request, HttpResponse.BodyHandlers.ofInputStream()).body();
	    } catch (Exception e) {
	        e.printStackTrace();
	        return null;
	    }
	}

	public static JSONObject getWebDataToJSON(String uri) {
	    return new JSONObject(getWebData(uri));
	}

	public static void openPage(URI uri) {
	    if (DikenEngine.isWeb()) {
	        WebBridge.openPage(uri.toString());
	        return;
	    }

	    if (Desktop.isDesktopSupported()) {
	        try {
	            Desktop.getDesktop().browse(uri);
	        } catch (IOException e) {
	            e.printStackTrace();
	        }
	    }
	}

	/**
	 * Checks if an input stream is gzipped.
	 * 
	 * @param in
	 * @return
	 */
	public static boolean isGZipped(InputStream in) {
		if (!in.markSupported()) {
			in = new BufferedInputStream(in);
		}
		in.mark(2);
		int magic = 0;
		try {
			magic = in.read() & 0xff | ((in.read() << 8) & 0xff00);
			in.reset();
		} catch (IOException e) {
			e.printStackTrace(System.err);
			return false;
		}
		return magic == GZIPInputStream.GZIP_MAGIC;
	}

	/**
	 * Checks if a file is gzipped.
	 * 
	 * @param f
	 * @return
	 */
	public static boolean isGZipped(File f) {
		int magic = 0;
		try {
			RandomAccessFile raf = new RandomAccessFile(f, "r");
			magic = raf.read() & 0xff | ((raf.read() << 8) & 0xff00);
			raf.close();
		} catch (Throwable e) {
			e.printStackTrace(System.err);
		}
		return magic == GZIPInputStream.GZIP_MAGIC;
	}
	
	/**
	 * @apiNote işlem bittikten sonra ne olursa olsun {@link JFrame#dispose()} edilmelidir!
	 * @return {@link javax.swing.JDialog}'u pencere gibi davranabilmesi için gizli bir frame verir
	 */
	public static JFrame getInvisibleFrame() {
		JFrame frame = new JFrame();
		frame.setUndecorated(true);
		frame.setSize(0, 0);
		frame.setLocationRelativeTo(null);
		frame.setFocusable(false);
		frame.setVisible(true);
		
		return frame;
	}

	public static <T> List<T> listAdd(List<T> list, T object) {
		list.add(object);
		return list;
	}
}
