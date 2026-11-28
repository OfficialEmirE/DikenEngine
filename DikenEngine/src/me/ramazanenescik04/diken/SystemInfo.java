package me.ramazanenescik04.diken;

/**
 * Represents the `SystemInfo` type within the DikenEngine `core` package.
 */
public class SystemInfo {
	
	public enum OS {
	    WINDOWS("win"),
	    LINUX("linux", "nux", "nix"),
	    MACOS("mac", "darwin"), // not tested
	    ANDROID("android"), // later
	    IOS("ios"), // later
	    FREEBSD("freebsd"), // not tested
	    OTHER(); 

	    private final String[] matchers;

	    OS(String... matchers) {
	        this.matchers = matchers;
	    }

	    public static OS detect(String osName) {
	        osName = osName.toLowerCase();
	        for (OS os : values()) {
	            for (String matcher : os.matchers) {
	                if (osName.contains(matcher)) {
	                    return os;
	                }
	            }
	        }
	        return OTHER;
	    }
	}

	
	public enum Architecture {
		X86("x86", "i386", "i486", "i586", "i686"),
	    X86_64("x86_64", "amd64"),
	    ARM("arm"),
	    ARM64("aarch64", "arm64"),
	    UNKNOWN();

	    private final String[] matchers;

	    Architecture(String... matchers) {
	        this.matchers = matchers;
	    }
	    
	    public static Architecture detect(String archName) {
	        archName = archName.toLowerCase();
	        for (Architecture arch : values()) {
	            for (String matcher : arch.matchers) {
	                if (archName.contains(matcher)) {
	                    return arch;
	                }
	            }
	        }
	        return UNKNOWN;
	    }
	}
	
	public static final SystemInfo instance = new SystemInfo();
	
	private SystemInfo.OS _os;
	private SystemInfo.Architecture _arch;

	private SystemInfo() {
		String osName = System.getProperty("os.name");
        String archName = System.getProperty("os.arch");

        _os = OS.detect(osName);
        _arch = Architecture.detect(archName);
	}
	
	public final SystemInfo.OS getOS() {
		return _os;
	}
	
	public final SystemInfo.Architecture getArch() {
		return _arch;
	}
}
