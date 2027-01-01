package me.ramazanenescik04.diken.game;

import java.awt.geom.Point2D;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import me.ramazanenescik04.diken.DikenEngine;
import me.ramazanenescik04.diken.game.io.Tag;
import me.ramazanenescik04.diken.game.nodes.Camera;
import me.ramazanenescik04.diken.game.services.UIService;
import me.ramazanenescik04.diken.game.services.Debris;
import me.ramazanenescik04.diken.game.services.Game;
import me.ramazanenescik04.diken.game.services.InputService;
import me.ramazanenescik04.diken.game.services.Lighting;
import me.ramazanenescik04.diken.game.services.PlayerService;
import me.ramazanenescik04.diken.game.services.RunService;
import me.ramazanenescik04.diken.game.services.Service;
import me.ramazanenescik04.diken.game.services.TweenService;
import me.ramazanenescik04.diken.game.services.Workspace;
import me.ramazanenescik04.diken.resource.Bitmap;
import me.ramazanenescik04.diken.resource.EnumResource;
import me.ramazanenescik04.diken.resource.IOResource;
import me.ramazanenescik04.diken.resource.IResource;
import me.ramazanenescik04.diken.resource.ResourceLocator;
import me.ramazanenescik04.diken.scripting.Script;
import me.ramazanenescik04.diken.tools.Pair;
import me.ramazanenescik04.diken.tools.WebBridge;
import me.ramazanenescik04.diken.gui.UniFont;
import me.ramazanenescik04.diken.gui.hitbox.Hitbox;
import me.ramazanenescik04.diken.log.ConsoleLog;
import me.ramazanenescik04.diken.log.ConsoleLog.LogType;
import me.ramazanenescik04.diken.renderer.FrameBitmapPool;

/**
 * Represents the `World` type within the DikenEngine `game.world` package.
 */
public class World implements Cloneable {
    private static final int MAX_COLLISION_PASSES = 6;
    
    public static final int MIN_WORLD_IO_VERSION = 2;
    public static final int WORLD_IO_VERSION = 6;

    public transient DikenEngine engine;
    
    private final Game root;
    public long lastUpdateTime = System.currentTimeMillis();
    
    public transient Map<String, IResource> resources;
    
    private Camera camera = new Camera();
    private Hitbox gameViewport, uiViewport;
    
    private Tag.Compound metadata = new Tag.Compound();

    public World(String gameName, Game rootNode) {
    	this.resources = new LinkedHashMap<String, IResource>();
    	this.loadResources();

    	if (rootNode == null) {
    		this.root = new Game(gameName);
    		this.root.allowThirdPartyResources = false;		
    	} else {
    		this.root = rootNode;
    	}
    	
    	initServices(this.root);
    }
    
    public World(String gameName) {
    	this(gameName, null);
    }
    
    private void loadResources() {
    	this.resources.put("empty", null);
    	this.addResource("sky", IOResource.loadResource(DikenEngine.class.getResourceAsStream("/sky.png"), EnumResource.IMAGE));
    	
    	this.addResource("default_font", UniFont.getFont("default_font"));
    }
    
    private void initServices(Game root) {
    	if (this.camera == null) {
    		this.camera = new Camera();
    	}
    	
    	var workspace = new Workspace();
    	addIfNotAvailable(workspace, camera);
    	addIfNotAvailable(root, workspace);
    	addIfNotAvailable(root, new PlayerService());
    	addIfNotAvailable(root, new Lighting());
    	addIfNotAvailable(root, new UIService());
    	addIfNotAvailable(root, new Debris());
    	addIfNotAvailable(root, new InputService());
    	addIfNotAvailable(root, new RunService(this));
    	addIfNotAvailable(root, new TweenService());
    }
    
    private void addIfNotAvailable(Node node, Node service) {
    	if (node.findFirstChildOfClass(service.getClass()) != null) {
    		return;
    	}
    	
    	node.addChild(service);
    }
    
    // --- Node Yönetimi ---
    
    public void addOptionalService(Class<? extends Service> serviceClass) {
		if (getService(serviceClass) == null) {
			try {
				root.addChild(serviceClass.getDeclaredConstructor().newInstance());
				DikenEngine.log("Service successfully added: " + serviceClass.getName());
			} catch (Exception e) {
				DikenEngine.errorLog("Service addition failed: " + serviceClass.getName(), e);
			}
		} else {
			DikenEngine.log("Service already exists, skipping: " + serviceClass.getName());
		}
	}
    
    public <T extends Service> T getService(Class<T> serviceClass) {
		return root.findFirstChildOfClass(serviceClass);
	}
    
    @SuppressWarnings("unchecked")
	public <T extends Service> T getService(String serviceName) {
    	var node = root.findFirstChild(serviceName);
    	
    	if (node instanceof Service) {
    		return (T) node;
    	}
		return null;
	}

    public List<Service> getServices() {
		return root.findByClass(Service.class);
	}

    public List<Node> getAllNodes() {
        List<Node> nodes = new ArrayList<>();
        collectNodes(root, nodes);
        return nodes;
    }
    
    private void collectNodes(Node node, List<Node> nodes) {
        nodes.add(node);
        for (Node child : node.getChildren()) {
            collectNodes(child, nodes);
        }
    }

    // --- Render ---

    public synchronized void render(Bitmap mainBitmap) {
    	var width = this.engine.getScaledWidth();
    	var height = this.engine.getScaledHeight();
    	
    	if (this.uiViewport == null) {
    		this.uiViewport = new Hitbox(0, 0, width, height);
    	} else {
    		this.uiViewport.setBounds(0, 0, width, height);
    	}
    	
        float activeZoom = Math.max(0.1f, camera.getZoom());
        int sceneWidth = Math.max(1, Math.round(width / activeZoom));
        int sceneHeight = Math.max(1, Math.round(height / activeZoom));
        camera.updateFollowingPosition(sceneWidth, sceneHeight);
        Bitmap sceneBitmap = FrameBitmapPool.newBitmap(sceneWidth, sceneHeight);
        
        if (this.gameViewport == null) {
    		this.gameViewport = new Hitbox(camera.getX(), camera.getY(), sceneWidth, sceneHeight);
    	} else {
    		this.gameViewport.setBounds(camera.getX(), camera.getY(), sceneWidth, sceneHeight);
    	}
        
        var workspace = this.getService(Workspace.class);
        var lighting = this.getService(Lighting.class);
        var ui = this.getService(UIService.class);
        
        lighting.drawSky(sceneBitmap, gameViewport);
        workspace.draw(sceneBitmap, gameViewport);
        lighting.applyLightOverlay(sceneBitmap, gameViewport, workspace);
        
        Bitmap worldBitmap;
        if (sceneWidth == width && sceneHeight == height) {
            worldBitmap = sceneBitmap;
        } else {
            // scaleInto overwrites every pixel, so avoid clearing this full-screen target.
            worldBitmap = FrameBitmapPool.newBitmap(width, height, false);
            sceneBitmap.scaleInto(worldBitmap);
        }
        
        mainBitmap.draw(worldBitmap, 0, 0);
        ui.draw(mainBitmap, uiViewport);
    }

    // --- Update & Collision ---

    public synchronized void tick(DikenEngine engine) {
    	if (this.engine == null)
    		this.engine = engine;
    	
        root.update(this, engine);
        
        RunService service = this.getRunService();

        if (service != null && service.isRunning()) {
        	checkCollisions(engine);
        } 	
    }

	private void checkCollisions(DikenEngine engine) {
		List<Instance> collidables = new ArrayList<>();
		collectCollidableNodes(this.getWorkspace(), collidables);

		for (int pass = 0; pass < MAX_COLLISION_PASSES; pass++) {
			boolean hadIntersection = false;

			for (int i = 0; i < collidables.size(); i++) {
				Instance a = collidables.get(i);

				for (int j = i + 1; j < collidables.size(); j++) {
					Instance b = collidables.get(j);
					Hitbox boxA = a.getGlobalAABB();
					Hitbox boxB = b.getGlobalAABB();

					if (boxA != null && boxB != null && boxA.intersects(boxB)) {
						hadIntersection = true;

						a.onCollision(b);
						b.onCollision(a);

						a.OnCollision.FireEvent(b);
						b.OnCollision.FireEvent(a);

						if (a.isSolid() && b.isSolid()) {
							Node.resolveCollision(a, b);
						}
					}
				}
			}

			if (!hadIntersection) {
				break;
			}
		}
	}

    // Yardımcı metod: Ağacı gezip hitbox'ı olanları bulur
    private void collectCollidableNodes(Node current, List<Instance> list) {
        if (current instanceof Instance inst && inst.getGlobalAABB() != null) {
            list.add(inst);
        }
        for (Node child : current.getChildren()) {
            collectCollidableNodes(child, list);
        }
    }
    
    public void startScripts() {
    	List<Script> scripts = this.root.findByClass(Script.class);
    	for (Script script : scripts) {
    		script.initialize(this);
    	}
    }
    
    public Point2D.Float worldToScreen(float worldX, float worldY) {
        float activeZoom = Math.max(0.1f, camera.getZoom());
        return new Point2D.Float((worldX - camera.getX()) * activeZoom, (worldY - camera.getY()) * activeZoom);
    }

    public Point2D.Float screenToWorld(float screenX, float screenY) {
        float activeZoom = Math.max(0.1f, camera.getZoom());
        return new Point2D.Float(screenX / activeZoom + camera.getX(), screenY / activeZoom + camera.getY());
    }

    // --- Setter/Getter ---

    public Camera getCamera() {
        return camera;
    }
    
    public Workspace getWorkspace() {
		return this.root.findFirstChildOfClass(Workspace.class);
	}
    
    public RunService getRunService() {
    	return this.root.findFirstChildOfClass(RunService.class);
	}
    
    public static void saveWorld(World theWorld, File outputFile) throws IOException {
    	try (DataOutputStream outStream = new DataOutputStream(new GZIPOutputStream(new FileOutputStream(outputFile)))) {
    		writeWorld(theWorld, outStream);
		}
    }
    
    public static void saveWorld(World theWorld, OutputStream outputStream) throws IOException {
    	try (DataOutputStream outStream = new DataOutputStream(new GZIPOutputStream(outputStream))) {
    		writeWorld(theWorld, outStream);
		}
    }
    
    public static byte[] saveWorldToBytes(World theWorld) throws IOException {
        ByteArrayOutputStream stream = new ByteArrayOutputStream();
        try (DataOutputStream outStream = new DataOutputStream(new GZIPOutputStream(stream))) {
            writeWorld(theWorld, outStream);
        }
        return stream.toByteArray();
    }
    
    public static World loadWorld(File outputFile) throws IOException, ReflectiveOperationException {
    	try (DataInputStream outStream = new DataInputStream(new BufferedInputStream(new GZIPInputStream(new FileInputStream(outputFile))))) {
    		return readWorld(outStream);
		}
    }
    
    public static World loadWorld(InputStream inputStream) throws IOException, ReflectiveOperationException {
    	try (DataInputStream outStream = new DataInputStream(new BufferedInputStream(new GZIPInputStream(inputStream)))) {
    		return readWorld(outStream);
		}
    }
    
    public static World loadWorldFromBytes(byte[] data) throws IOException, ReflectiveOperationException {
        try (DataInputStream outStream = new DataInputStream(new BufferedInputStream(new GZIPInputStream(new ByteArrayInputStream(data))))) {
            return readWorld(outStream);
        }
    }
    
    private static void writeWorld(World theWorld, DataOutputStream outStream) throws IOException {
        outStream.writeUTF("DikenEngine-WorldFile");
        outStream.writeInt(WORLD_IO_VERSION);
        
        byte[] metadata = theWorld.metadata.toBytes();
        outStream.writeInt(metadata.length);
        outStream.write(metadata);
        
        outStream.writeUTF(theWorld.root.name);
        outStream.writeLong(System.currentTimeMillis());
        
        outStream.writeInt(theWorld.resources.size() - 1);
        for (var entry : theWorld.resources.entrySet()) {
            IResource resource = entry.getValue();
            
            if (resource == null)
            	continue;
            
            outStream.writeUTF(entry.getKey());
            outStream.writeUTF(resource.getClass().getName());
            
            ByteArrayOutputStream stream = new ByteArrayOutputStream();
            resource.saveResource(new DataOutputStream(stream));
            outStream.writeInt(stream.size());
            outStream.write(stream.toByteArray());
        }
        
        theWorld.root.sendDisposeAllNodes(theWorld.root);
        
        Node.saveNode(theWorld.root, outStream);
    }
    
    private static World readWorld(DataInputStream outStream) throws IOException, ReflectiveOperationException {
        String signature = outStream.readUTF();
        if (!signature.equals("DikenEngine-WorldFile")) {
            throw new IOException("DikenEngine World Dosyası Değil!");
        }
        
        int worldVersion = outStream.readInt();
        if (worldVersion < MIN_WORLD_IO_VERSION) {
        	throw new IOException("Dünya yükleme sistemi, eski dünya dosyaları yüklemeyi desteklemiyor! (şimdilik)");
        }
        
        Tag.Compound metadata = new Tag.Compound();
        if (worldVersion > 5) {
        	int length = outStream.readInt();
        	if (length < 0) {
                throw new IOException("Geçersiz veri uzunluğu: " + length);
            }

            byte[] bytes = outStream.readNBytes(length);
            
            if (bytes.length != length) {
                throw new EOFException("Dosya beklenenden erken bitti.");
            }
            
            metadata = Tag.Compound.fromBytes(bytes);
        }
        
        String gameName = outStream.readUTF();
        long lastUpdateTime = outStream.readLong();
        int resourceLenght = outStream.readInt();
        
        Map<String, IResource> resources = new LinkedHashMap<>();
        resources.put("empty", null);
        
        for (int i = 0; i < resourceLenght; i++) {
            String key = outStream.readUTF();
            String className = outStream.readUTF();
            int lenght = outStream.readInt();
            byte[] data = new byte[lenght];
            outStream.readFully(data);
            
            var in = new ByteArrayInputStream(data);
            var resource = IResource.loadResource(new DataInputStream(in), className);
            
            resources.put(key, resource);
        }
        
        Game rootNode = (Game) Node.loadNode(outStream, worldVersion);
		rootNode.sendReloadAllNodes(rootNode);
		
		World world = new World(gameName, rootNode);
		world.lastUpdateTime = lastUpdateTime;
		
		resources.values().forEach(world::reloadResources);
		
		world.resources = resources;
		world.metadata = metadata;
		return world;
    }
    
    public byte[] saveResources() throws IOException {
    	var byteArrayIS = new ByteArrayOutputStream();
    	var outStream = new DataOutputStream(byteArrayIS);
    	
    	outStream.writeInt(resources.size() - 1);
        for (var entry : resources.entrySet()) {
            IResource resource = entry.getValue();
            
            if (resource == null)
            	continue;
            
            outStream.writeUTF(entry.getKey());
            outStream.writeUTF(resource.getClass().getName());
            
            ByteArrayOutputStream stream = new ByteArrayOutputStream();
            resource.saveResource(new DataOutputStream(stream));
            outStream.writeInt(stream.size());
            outStream.write(stream.toByteArray());
        }
    	
    	return byteArrayIS.toByteArray();
    }
    
    public static LinkedHashMap<String, IResource> loadResources(byte[] byteList) throws IOException, ReflectiveOperationException {
    	var outStream = new DataInputStream(new ByteArrayInputStream(byteList));
    	
    	int resourceLenght = outStream.readInt();
        
    	LinkedHashMap<String, IResource> resources = new LinkedHashMap<>();
        resources.put("empty", null);
        
        for (int i = 0; i < resourceLenght; i++) {
            String key = outStream.readUTF();
            String className = outStream.readUTF();
            int lenght = outStream.readInt();
            byte[] data = new byte[lenght];
            outStream.readFully(data);
            
            var in = new ByteArrayInputStream(data);
            var resource = IResource.loadResource(new DataInputStream(in), className);
            
            resources.put(key, resource);
        }
    	
    	outStream.close();
		return resources;
    }
    
    public IResource[] getResources(EnumResource animation) {
    	List<IResource> values = new ArrayList<>();
    	
    	for (var entry : resources.entrySet()) {
    		EnumResource entryResource = entry.getValue().getResourceType();
    		
    		if (animation == null || animation.equals(entryResource)) {
    			values.add(entry.getValue());
    		}
    	}
    	
		return values.toArray(IResource[]::new);
	}
    
    public String[] getResourceKeys(EnumResource animation) {
    	List<String> keys = new ArrayList<>();
    	
    	for (var entry : resources.entrySet()) {
    		EnumResource entryResource = entry.getValue().getResourceType();
    		
    		if (animation == null || animation.equals(entryResource)) {
    			keys.add(entry.getKey());
    		}
    	}
    	
		return keys.toArray(new String[keys.size()]);
	}
    
	@SuppressWarnings("unchecked")
	public <T extends IResource> T getResource(String key, EnumResource expectedType) {
		if (key == null || expectedType == null) {
            throw new IllegalArgumentException("Key veya EnumResource null olamaz!");
        }
		
		IResource res = resources.get(key);
		
		if (res == null) {
			if (this.root.allowThirdPartyResources && (key.startsWith("http://") || key.startsWith("https://"))) {
				res = HttpLoadResource(expectedType, key);
			} else if (key.contains(":")) {
				var splitted = key.split(":");
				
				res = ResourceLocator.getResource(
						new ResourceLocator.ResourceKey(splitted[0], splitted[1])
				);
			}
		}
		
		if (res != null && !res.resourceIs(expectedType))
			return null;
		
        return (T) res;
    }
    
    public World addResource(String key, IResource resource) {
        if (key == null || resource == null) {
            throw new IllegalArgumentException("Key veya Resource null olamaz!");
        }

        if (resources.containsKey(key)) {
        	ConsoleLog.sendLog(LogType.C_WARN, key + " zaten kayıtlı, üzerine yazılıyor...");
        }

        resources.put(key, resource);
        return this;
    }
    
    public World addResource(Pair<String, ? extends IResource> entry) {
		return addResource(entry.first, entry.second);
    }
    
    public IResource removeResource(String key) {
        IResource res = resources.remove(key);
        
        if (res != null) {
        	res.disponse();
            ConsoleLog.sendLog(key + " başarıyla kaldırıldı.");
        }
        return res;
    }

    public void clearAllResources() {
    	resources.values().forEach(this::disposeResources);
        
        resources.clear();
    }
    
    public Game getRoot() {
    	return this.root;
    }
    
    public Tag.Compound getMetadata() {
    	return this.metadata;
    }
    
    private void reloadResources(IResource res) {
    	if (res != null)
    		res.reload();
    }
    
    private void disposeResources(IResource res) {
    	if (res != null)
    		res.disponse();
    }
    
    public void disposeNodes() {
		this.root.sendDisposeAllNodes(root);
	}

	public void reloadNodes() {
		this.root.sendReloadAllNodes(root);
	}
	
	private IResource HttpLoadResource(EnumResource type, String url) {
		try {
			if (DikenEngine.isWeb()) {
				return IOResource.loadResource(WebBridge.fetchStream(url), type);
			}
			
			var httpClient = HttpClient.newHttpClient();
			var httpRequestBuilder = HttpRequest.newBuilder(URI.create(url))
					.GET()
					.header("User-Agent",
							"Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:151.0) Gecko/20100101 Firefox/151.0");

			var response = httpClient.send(httpRequestBuilder.build(), HttpResponse.BodyHandlers.ofInputStream());

			return IOResource.loadResource(response.body(), type);
		} catch (Exception e) {
			DikenEngine.errorLog("HttpSend Error: " + e.getMessage());
		}
		
		return null;
	}
    
    public World copy() {
    	Game copyRoot;
    	if (root == null) {
    		copyRoot = new Game(new String(this.root.name));
    	} else
    		copyRoot = (Game) this.root.copy();
    	
    	copyRoot.sendReloadAllNodes(copyRoot);
    	World copyWorld = new World(new String(this.root.name), copyRoot);
		copyWorld.resources = new LinkedHashMap<String, IResource>(this.resources);
		copyWorld.resources.values().forEach(this::reloadResources);
		copyWorld.lastUpdateTime = System.currentTimeMillis();
		copyWorld.camera = copyRoot
				.findFirstChildOfClass(Workspace.class)
				.findFirstChildOfClass(Camera.class);
		copyWorld.camera.setZoom(this.camera.getZoom());
		copyWorld.root.sendReloadAllNodes(copyWorld.root);
		return copyWorld;
    }
}
