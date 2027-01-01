package me.ramazanenescik04.diken.game;

import java.awt.Point;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import me.ramazanenescik04.diken.DikenEngine;
import me.ramazanenescik04.diken.game.event.Event;
import me.ramazanenescik04.diken.game.io.Tag;
import me.ramazanenescik04.diken.game.setting.EnumSettingType;
import me.ramazanenescik04.diken.game.setting.Setting;
import me.ramazanenescik04.diken.game.setting.SettingCategory;
import me.ramazanenescik04.diken.gui.hitbox.Hitbox;
import me.ramazanenescik04.diken.resource.ArrayBitmap;
import me.ramazanenescik04.diken.resource.Bitmap;
import me.ramazanenescik04.diken.resource.ResourceLocator;
import me.ramazanenescik04.diken.scripting.LuaDoc;
import me.ramazanenescik04.diken.scripting.Script;
import me.ramazanenescik04.diken.scripting.coerce.DontCoerce;
import me.ramazanenescik04.diken.tools.ListAdapter;
import me.ramazanenescik04.diken.tools.ObservableList;
import me.ramazanenescik04.diken.tools.Utils;

// Java 25 ile gelen özellikleri kullanabiliriz ama temel yapı sağlam olmalı.
/**
 * Represents the `Node` type within the DikenEngine `game` package.
 */
public abstract class Node implements Cloneable {
	// Child listeners
	public final Event OnAddChild = new Event();
	public final Event OnRemoveChild = new Event();
	public final Event OnInsertChild = new Event();
	public final Event OnReplaceChild = new Event();
	
	// Descendant listeners
	public final Event OnAddDescendant = new Event();
	public final Event OnRemoveDescendant = new Event();
	public final Event OnInsertDescendant = new Event();
	public final Event OnReplaceDescendant = new Event();
	public final Event OnParentChangedDescendant = new Event();
	public final Event OnPropertyChangedDescendant = new Event();
	
	// Default listeners
	public final Event OnUpdate = new Event();
	public final Event OnDispose = new Event();
	public final Event OnReload = new Event();
	public final Event OnDestroy = new Event();
	public final Event OnParentChanged = new Event();
	public final Event OnPropertyChanged = new Event();
	
	// Render listeners
	public final Event OnPreRender = new Event();
    public final Event OnPostRender = new Event();
	
	// Hiyerarşi
    protected Node parent;
    protected List<Node> children = new ObservableList<>();
    private UUID netId;
    
    // Temel Özellikler
    protected String name;
    
    protected boolean debug = false;
    protected boolean archivable = true; // Kaydedilebilir mi?
    protected boolean removed = false;
    protected int zIndex = 0;
    
    private long lastCacheUpdate;
    private static final long CACHE_INTERVAL = 50_000_000L;
    private Map<String, Setting<?>> propertyCache, oldPropertyCache;
    
    public enum EIOptions {
    	Disable_Scripts,
    	Allow_Resources, 
    }

    // Constructor
    public Node() {
    	this("BaseNode");
    }
    
    public Node(String name) {
        this.name = name;
        this.netId = UUID.randomUUID();
    }
    
    @Deprecated
    public Node(DataInputStream in) throws IOException {
        this.netId = UUID.fromString(in.readUTF());
    }

    // --- Hiyerarşi Yönetimi ---
    
    public void setListAdapter(ListAdapter<Node> l) {
    	((ObservableList<Node>) children).setListAdapter(l);
    }

    public void addChild(Node child) {    	
    	OnAddChild.FireEvent(child);
    	
        if (child.parent != null) {
            child.parent.removeChild(child); // Eski ailesinden kopar
        }
        child.parent = this;
        children.add(child);
        child.onAdded(); // 3. Lifecycle Event
        
        notifyAncestors(OnAddDescendant, child);
    }
    
    public void insertChild(int index, Node child) {
    	OnInsertChild.FireEvent(child, index); // 3. Lifecycle Event
    	notifyAncestors(OnInsertDescendant, child, index);
    	
    	if (child == null || child == this || this.isDescendantOf(child)) {
    		return;
    	}
    	
    	index = Math.max(0, Math.min(index, children.size()));
    	
    	if (child.parent == this) {
    		int currentIndex = children.indexOf(child);
    		if (currentIndex < 0) {
    			return;
    		}
    		if (currentIndex < index) {
    			index--;
    		}
    		children.remove(currentIndex);
    		children.add(Math.max(0, Math.min(index, children.size())), child);
    		return;
    	}
    	
    	if (child.parent != null) {
    		child.parent.children.remove(child);
    		child.onRemoved();
    		child.parent = null;
    	}
    	
    	child.parent = this;
    	children.add(index, child);
    	child.onAdded();
    }
    
    public int getChildIndex(Node child) {
    	return children.indexOf(child);
    }
    
    public boolean isDescendantOf(Node other) {
    	if (other == null) {
    		return false;
    	}
    	
    	Node current = this.parent;
    	while (current != null) {
    		if (current == other) {
    			return true;
    		}
    		current = current.parent;
    	}
    	
    	return false;
    }

    public void removeChild(Node child) {
    	if (child == null) return;
    	
    	OnRemoveChild.FireEvent(child); // 3. Lifecycle Event
    	
        if (children.remove(child)) {
            child.onRemoved(); // 3. Lifecycle Event
            child.parent = null;
        }
        
        notifyAncestors(OnRemoveDescendant, child);
    }
    
    @DontCoerce
    public void notifyAncestors(Event eventName, Object... datas) {
        var current = this;
        while (current != null) {
        	eventName.FireEvent(datas);
        	current = current.parent;
        }
    }
    
    public void replaceChild(Node oldChild, Node newChild) {
    	OnReplaceChild.FireEvent(oldChild, newChild); // 3. Lifecycle Event
    	notifyAncestors(OnReplaceDescendant, oldChild, newChild);
    	
        int index = children.indexOf(oldChild);
        if (index < 0) {
            return;
        }
        
        oldChild.onRemoved();
        oldChild.parent = null;
        newChild.parent = this;
        children.set(index, newChild);
        newChild.onAdded();
    }
    
    public Node getParent() {
    	return parent;
    }
    
    public void setParent(Node newParent) {
    	OnPropertyChanged.FireEvent("Parent", this.parent, newParent);
    	OnParentChanged.FireEvent(this.parent, newParent);
    	notifyAncestors(OnParentChangedDescendant, this.parent, newParent);
    	
    	if (newParent == null && this.parent != null) {
    		this.parent.removeChild(this);
    	} else if (newParent != null){
    		newParent.addChild(this);
    	}
    }

    protected boolean shouldRenderSelf(Hitbox viewport) {
    	if (isCameraIndependent() || viewport == null) {
    		return true;
    	}
    	
    	if (this instanceof Instance instance) {
    	    Hitbox globalBox = instance.getGlobalAABB();
    	    if (globalBox == null) {
    	        return true;
    	    }
    	    return globalBox.intersects(viewport);
    	}
    	
    	return true;
    }
    
    public void draw(Bitmap btp, Hitbox viewport) {
		List<Node> sortedChildren = sortChildrenForDraw(children);
    	
		for (int i = 0; i < sortedChildren.size(); i++) {
            Node child = sortedChildren.get(i);
            child.draw(btp, viewport);
        }
		
		OnPostRender.FireEvent();
	}

	/** Sorts opted-in instance siblings by depth while preserving ZIndex slots for other nodes. */
	protected static List<Node> sortChildrenForDraw(List<Node> source) {
		List<Node> sorted = new ArrayList<>(source);
		sorted.sort(Comparator.comparingInt(Node::getZIndex));

		List<Integer> ySortPositions = new ArrayList<>();
		List<Instance> ySortedInstances = new ArrayList<>();
		for (int i = 0; i < sorted.size(); i++) {
			Node child = sorted.get(i);
			if (child instanceof Instance instance && instance.isSortByY()) {
				ySortPositions.add(i);
				ySortedInstances.add(instance);
			}
		}
		ySortedInstances.sort(Comparator.comparingInt(Instance::getGlobalDepthY)
				.thenComparingInt(Instance::getZIndex));
		for (int i = 0; i < ySortPositions.size(); i++) {
			sorted.set(ySortPositions.get(i), ySortedInstances.get(i));
		}
		return sorted;
	}
    
    protected int getRenderX() {
    	return getGlobalX();
    }
    
    protected int getRenderY() {
    	return getGlobalY();
    }
    
    protected boolean isCameraIndependent() {
    	return false;
    }

    // --- Collision & Logic ---

    public void update(World world, DikenEngine engine) {
        // Override edilebilir logic
    	OnUpdate.FireEvent();
    	
    	long now = System.nanoTime();

    	// check property changed
	    if (propertyCache == null || now - lastCacheUpdate >= CACHE_INTERVAL) {
	    	oldPropertyCache = propertyCache;
	        propertyCache = generateNodeSettings();
	        lastCacheUpdate = now;
	        
	        if (oldPropertyCache != null) {
	        	for (var entry : propertyCache.entrySet()) {
	                String key = entry.getKey();

	                Setting<?> oldSetting = oldPropertyCache.get(key);
	                Setting<?> newSetting = entry.getValue();

	                if (oldSetting == null) continue;
	                
	                var oldValue = oldSetting.getValue();
	                var newValue = newSetting.getValue();

	                if (!Objects.deepEquals(oldValue, newValue)) {
	                	OnPropertyChanged.FireEvent(key, oldValue, newValue);
	                    notifyAncestors(OnPropertyChangedDescendant, key, oldValue, newValue);
	                }
	            }
	        }
	    }
        
    	// Çocukları güncelle
        for (int i = 0; i < this.children.size(); i++) {
        	Node child = this.children.get(i);
        	if (child.isRemoved()) {
        		child.invalidateSettings();
        		children.remove(child);
        		continue;
        	}
        	
            child.update(world, engine);
        }
    }

    // Global pozisyonu bulmak için parent zincirini takip et
    public int getGlobalX() {
        if (parent instanceof Instance parentInstance) {
            return parentInstance.getGlobalX();
        }
        return 0;
    }

    public int getGlobalY() {
        if (parent instanceof Instance parentInstance) {
            return parentInstance.getGlobalY();
        }
        return 0;
    }
    
    public Point toPoint() {
		return new Point(getGlobalX(), getGlobalY());
	}
    
    public List<Node> getChildren() {
		return new ArrayList<>(children); // Kopya döndür
	}
    
    public String getFullName() {
    	String fullName = "";
    	var current = this;
        while (current != null) {
        	if (fullName.isEmpty()) {
        		fullName = current.getName();
        	} else {
        		fullName = current.getName() + "." + fullName;
        	}
        	current = current.parent;
        }
        
        return fullName;
	}
    
    public StringBuilder printTree(boolean printConsole) {
        StringBuilder builder = new StringBuilder();
        generateTreeString(this, "", true, builder);
        
        if (printConsole) {
            System.out.println(builder.toString());
        }
        return builder;
    }

    private void generateTreeString(Node node, String prefix, boolean isLast, StringBuilder builder) {
        // Mevcut düğümü ekle
        builder.append(prefix)
               .append(isLast ? "└── " : "├── ")
               .append(node.name) // Düğüm ismine göre uyarla
               .append("\n");

        // Çocuk düğümleri gez
        List<Node> children = node.getChildren();
        for (int i = 0; i < children.size(); i++) {
            String newPrefix = prefix + (isLast ? "    " : "│   ");
            boolean lastChild = (i == children.size() - 1);
            generateTreeString(children.get(i), newPrefix, lastChild, builder);
        }
    }
    
    public List<Node> find(Predicate<Node> condition) {
        List<Node> results = new ArrayList<>();
        searchInternal(this, condition, results);
        return results;
    }

    private void searchInternal(Node node, Predicate<Node> condition, List<Node> results) {
        if (condition.test(node)) {
            results.add(node);
        }
        
        // Çocukları doğrudan döngüyle gezmek Stream'den daha hızlıdır
        List<Node> children = node.getChildren();
        for (int i = 0; i < children.size(); i++) {
            searchInternal(children.get(i), condition, results);
        }
    }

    // Kullanım kolaylığı sağlayan "Wrapper" metotlar
    public List<Node> findByName(String name) {
        return find(n -> n.getName().equalsIgnoreCase(name));
    }

	public <T> List<T> findByClass(Class<T> clazz) {
        @SuppressWarnings("unchecked")
		List<T> found = (List<T>) find(clazz::isInstance);
        return found;
    }
	
	public List<Node> findByNetId(UUID target) {
		return find(n -> n.getNetId().equals(target));
	}
	
	/**
	 * İsme göre ilk bulduğu düğümü döndürür. Hiç bulamazsa null döner.
	 */
	public Node findFirstChild(String name) {
	    // Önce doğrudan çocuklarına bak (Hız için)
	    for (Node child : getChildren()) {
	        if (child.getName().equalsIgnoreCase(name)) {
	            return child;
	        }
	    }
	    
	    return null;
	}
	
	public Node findFirstChildByNetId(UUID netId) {
	    if (netId == null) {
	        return null;
	    }
	    
	    if (netId.equals(this.netId)) {
	        return this;
	    }
	    
	    for (Node child : getChildren()) {
	        Node found = child.findFirstChildByNetId(netId);
	        if (found != null) {
	            return found;
	        }
	    }
	    
	    return null;
	}
	
	// Property özelliği
	
	@DontCoerce
    public Map<String, Setting<?>> getPropertyMap0() {
		if (propertyCache == null)
			propertyCache = generateNodeSettings();

	    return propertyCache;
    }
	
	@LuaDoc(description = "returns a list of properties that cannot be changed.")
	public Map<String, Object> getPropertyMap() {
		Map<String, Object> settings = new HashMap<>();

		getPropertyMap0().entrySet().forEach(e -> {
			settings.put(e.getKey(), e.getValue().getValue());
		});

        return Map.copyOf(settings);
	}
    
    private Map<String, Setting<?>> generateNodeSettings() {
        Map<String, Setting<?>> settings = new HashMap<>();

        this.getNodeSettings().forEach(e -> {
        	e.getSettings().forEach(j -> {
        		settings.put(j.getName(), j);
        	});
        });

        return settings;
    }
	
    public Object getProperty(String name) {
        Setting<?> setting = getPropertyMap0().get(name);

        if (setting == null)
            throw new IllegalArgumentException("Geçersiz property: " + name);

        return setting.getValue();
    }
    
    @SuppressWarnings("unchecked")
    @DontCoerce
    public <T> void setProperty(String name, T value) {
        var property = getPropertyMap0().get(name);

        if (property == null)
            throw new IllegalArgumentException("Geçersiz property: " + name);

        if (value == null || !property.getTypeClass().isInstance(value))
            throw new IllegalArgumentException("Property türü yanlış: " + name);
        
        var realProperty = ((Setting<T>) property);
        
        T oldValue = realProperty.getValue();
        if (Objects.deepEquals(oldValue, value)) return;
        realProperty.setValue(value);
        T newValue = realProperty.getValue();
        if (!Objects.deepEquals(oldValue, newValue)) {
            OnPropertyChanged.FireEvent(name, oldValue, newValue);
            notifyAncestors(OnPropertyChangedDescendant, name, oldValue, newValue);
        }
    }
	
    @DontCoerce
	public void invalidateSettings() {
        propertyCache = null;
        oldPropertyCache = null;
    }
 
	/**
	 * Belirli bir Class tipindeki ilk düğümü döndürür.
	 */
	@SuppressWarnings("unchecked")
	public <T extends Node> T findFirstChildOfClass(Class<T> clazz) {
	    // Önce doğrudan çocuklara bak
	    for (Node child : getChildren()) {
	        if (clazz.isInstance(child)) {
	            return (T) child;
	        }
	    }
	    
	    return null;
	}
	
	public List<Node> getDescendants() {
	    List<Node> descendants = new ArrayList<>();
	    for (Node child : getChildren()) {
	        descendants.add(child);
	        descendants.addAll(child.getDescendants());
	    }
	    return descendants;
	}
	
	public void sendDisposeAllNodes(Node parent) {
	    for (Node child : parent.children) {
	        sendDisposeAllNodes(child);
	    }
	    parent.OnDispose.FireEvent();
	    parent.dispose();
	}
	
	public void sendReloadAllNodes(Node parent) {
	    for (Node child : parent.children) {
	    	sendReloadAllNodes(child);
	    }
	    parent.OnReload.FireEvent();
	    parent.reloadNode();
	}
	
	public String getName() {
		return (name);
	}
	
	public UUID getNetId() {
		return this.netId;
	}
	
	public void setName(String name) {
		OnPropertyChanged.FireEvent("name", this.name, name);
		this.name = name;
	}
    
    public void onCollision(Node other) {
    }
    
    public Node getRootNode() {
        Node current = this;
        while (current.getParent() != null) {
            current = current.getParent();
        }
        return current;
    }
    
    public static void resolveCollision(Instance a, Instance b) {
        Hitbox boxA = a.getGlobalAABB();
        Hitbox boxB = b.getGlobalAABB();
        if (boxA == null || boxB == null) return;

        // Overlap hesapla
        int aL = boxA.getX(), aR = aL + boxA.getWidth();
        int aT = boxA.getY(), aB = aT + boxA.getHeight();
        int bL = boxB.getX(), bR = bL + boxB.getWidth();
        int bT = boxB.getY(), bB = bT + boxB.getHeight();

        int overlapX = Math.min(aR, bR) - Math.max(aL, bL);
        int overlapY = Math.min(aB, bB) - Math.max(aT, bT);

        if (overlapX <= 0 || overlapY <= 0) return;

        boolean aAnchored = a.isAnchored();
        boolean bAnchored = b.isAnchored();
        if (aAnchored && bAnchored) return;

        // SAT: en küçük overlap ekseninde resolve et
        // Eşit durumda X tercih edilir (arbitrary ama tutarlı)
        if (overlapX <= overlapY) {
            // X ekseninde resolve
            // A'nın sağ kenarı mı B'nin sol kenarına daha yakın?
            int fromLeft  = aR - bL; // A sağdan B'ye girmiş
            int fromRight = bR - aL; // A soldan B'ye girmiş

            int pushX;
            int dirA, dirB; // +1 veya -1

            if (fromLeft < fromRight) {
                // A sağdan çarpmış → A'yı sola, B'yi sağa
                pushX = fromLeft;
                dirA = -1;
                dirB = +1;
            } else {
                // A soldan çarpmış → A'yı sağa, B'yi sola
                pushX = fromRight;
                dirA = +1;
                dirB = -1;
            }

            if (!aAnchored && !bAnchored) {
                int halfA = pushX / 2;
                int halfB = pushX - halfA;
                a.setX(a.getX() + dirA * halfA);
                b.setX(b.getX() + dirB * halfB);
            } else if (!aAnchored) {
                a.setX(a.getX() + dirA * pushX);
            } else {
                b.setX(b.getX() + dirB * pushX);
            }

        } else {
            // Y ekseninde resolve
            int fromTop    = aB - bT; // A yukarıdan girmiş
            int fromBottom = bB - aT; // A aşağıdan girmiş

            int pushY;
            int dirA, dirB;

            if (fromTop < fromBottom) {
                // A yukarıdan çarpmış → A'yı yukarı, B'yi aşağı
                pushY = fromTop;
                dirA = -1;
                dirB = +1;
            } else {
                // A aşağıdan çarpmış → A'yı aşağı, B'yi yukarı
                pushY = fromBottom;
                dirA = +1;
                dirB = -1;
            }

            if (!aAnchored && !bAnchored) {
                int halfA = pushY / 2;
                int halfB = pushY - halfA;
                a.setY(a.getY() + dirA * halfA);
                b.setY(b.getY() + dirB * halfB);
            } else if (!aAnchored) {
                a.setY(a.getY() + dirA * pushY);
            } else {
                b.setY(b.getY() + dirB * pushY);
            }
        }
    }

    public boolean isDebugRenderer() {
		return debug;
	}

	public void setDebugRenderer(boolean debug) {
		OnPropertyChanged.FireEvent("debug", this.debug, debug);
		this.debug = debug;
	}
	
	public boolean isArchivable() {
		return archivable;
	}
	
	public void setArchivable(boolean archivable) {
		OnPropertyChanged.FireEvent("archivable", this.archivable, archivable);
		this.archivable = archivable;
	}
	
	public void removeNode() {
		OnPropertyChanged.FireEvent("removed", this.removed, true);
		this.removed = true;
		OnDestroy.FireEvent();
	}
	
	public boolean isRemoved() {
		return this.removed;
	}
	
    public void setZIndex(int zIndex) {
    	OnPropertyChanged.FireEvent("zIndex", this.zIndex, zIndex);
        this.zIndex = zIndex;
    }
	
	public int getZIndex() {
        return this.zIndex;
    }
	
	public List<SettingCategory> getNodeSettings() {
		var key = new SettingCategory.SettingKey(Node.class, "Node", ((ArrayBitmap) ResourceLocator.getResource("editor_icons")).getBitmap(8, 1));
		
		var list = new ArrayList<SettingCategory>();
		list.add(this.generateDefaultSettings(key));
		return list;
	}
	
	private SettingCategory generateDefaultSettings(SettingCategory.SettingKey key) {
		var s = SettingCategory.createSettingCategory(key)
				.addSetting(new Setting<>("ClassName", getClass().getSimpleName(), String.class, EnumSettingType.UNKNOWN).setChangeable(false))
				.addSetting(new Setting<>("Name", name, String.class, EnumSettingType.TEXT_FIELD).addChangeListener(this::setName))
				.addSetting(new Setting<>("Parent", parent, Node.class, EnumSettingType.OBJECT_SELECT).addChangeListener(this::setParent))
				.addSetting(new Setting<>("DebugRenderer", debug, Boolean.class, EnumSettingType.CHECK_BOX).addChangeListener(this::setDebugRenderer))
				.addSetting(new Setting<>("Archivable", archivable, Boolean.class, EnumSettingType.CHECK_BOX).addChangeListener(this::setArchivable))
				.addSetting(new Setting<>("ZIndex", zIndex, Integer.class, EnumSettingType.TEXT_FIELD).addChangeListener(this::setZIndex));
		return s;
	}
	
	public void saveNodeData(DataOutputStream out) throws IOException {
		out.writeUTF(name);
		out.writeBoolean(debug);
		out.writeBoolean(archivable);
		out.writeBoolean(removed);
		out.writeInt(zIndex);
	}
	
	public void loadNodeData(DataInputStream in) throws IOException {
		this.name = in.readUTF();
		this.debug = in.readBoolean();
		this.archivable = in.readBoolean();
		this.removed = in.readBoolean();
		this.zIndex = in.readInt();
	}
	
	public void saveNodeData(Tag.Compound tag) {
		tag.putUUID("netId", this.netId);
		tag.putString("name", name);
	}
	
	public void loadNodeData(Tag.Compound tag) {
		this.netId = tag.getUUID("netId", this.netId);
		this.name = tag.getString("name", this.name);
	}
	
	public static void exportNode(File file, Node node, Node.EIOptions... eiOptions) throws IOException {
		if (eiOptions == null) eiOptions = new EIOptions[] {};
		node = node.copy();
		
		try (var out = new DataOutputStream(new GZIPOutputStream(new java.io.FileOutputStream(file)))) {
			out.writeUTF("DikenEngine-NodeFile-" + World.WORLD_IO_VERSION);
			
			boolean containsResources = false;

			for (EIOptions eiOption : eiOptions) {
			    if (eiOption == EIOptions.Disable_Scripts) {
			        node.findByClass(Script.class).forEach(e -> e.setEnabled(false));

			    } else if (eiOption == EIOptions.Allow_Resources) {
			        containsResources = true;
			    }
			}

			out.writeBoolean(containsResources);

			if (containsResources) {
			    var world = DikenEngine.getEngine().getWorld();
			    byte[] resourceArray = world.saveResources();

			    out.writeInt(resourceArray.length);
			    out.write(resourceArray);
			}
			
			node.sendDisposeAllNodes(node);
			saveNode(node, out);
		}
	}
	
	public static Node importNode(File file, Node.EIOptions... eiOptions) throws IOException {
		if (eiOptions == null) eiOptions = new EIOptions[] {};
		boolean isGZIPFile = Utils.isGZipped(file);

		var fileIn = new FileInputStream(file);
		try (var in = new DataInputStream(new BufferedInputStream(isGZIPFile ? new GZIPInputStream(fileIn) : fileIn))) {
			String signature = in.readUTF();

			int version;

			if ("DikenEngine-NodeFile".equals(signature)) {
			    version = World.MIN_WORLD_IO_VERSION;
			} else if (signature.startsWith("DikenEngine-NodeFile-")) {
			    try {
			        version = Integer.parseInt(signature.substring("DikenEngine-NodeFile-".length()));
			    } catch (NumberFormatException e) {
			        throw new IOException("Geçersiz dosya sürümü!", e);
			    }
			} else {
			    throw new IOException("DikenEngine NodeFile Dosyası Değil!");
			}
			
			boolean enableScripts = true;
			boolean containsResources = in.readBoolean();
			if (version >= 4) {
				for (EIOptions eiOption : eiOptions) {
					if (eiOption == EIOptions.Disable_Scripts) {
						enableScripts = false;
					} else if (eiOption == EIOptions.Allow_Resources) {
						if (containsResources) {
						    int resourceLength = in.readInt();
						    byte[] resources = in.readNBytes(resourceLength);

						    var world = DikenEngine.getEngine().getWorld();
						    world.resources.putAll(World.loadResources(resources));
						}
					}
				}
			}
			
			var node = loadNode(in, version);
			for (var script : node.findByClass(Script.class)) {
				script.setEnabled(enableScripts);
			}
			node.sendReloadAllNodes(node);
			return node;
		} catch (ReflectiveOperationException e) {
			e.printStackTrace();
		}
		return null;
	}
	
	public static Node loadNode(DataInputStream inStream, int ver) throws IOException {		
        String className = inStream.readUTF();
        int childCount = inStream.readInt();
        
        Node node;
        try {
            Class<?> clazz = Class.forName(className);
            node = (Node) clazz.getConstructor().newInstance();
            
            if (ver < 6) {
                if (ver == 5 && inStream.markSupported())
                    inStream.mark(65536);

                try {
                    node.netId = UUID.fromString(inStream.readUTF());
                } catch (IllegalArgumentException e) {
                    if (ver != 5)
                        throw e;

                    inStream.reset();
                }
            }
            
            node.loadNodeData(inStream);
        } catch (Exception e) {
           throw new IOException("!KRITIK HATA! Node sınıfı yüklenemedi: " + className, e);
        }
        
        //TODO: Her yeni world io sürümünde değiştir!
        if (ver > World.MIN_WORLD_IO_VERSION) {
        	int length = inStream.readInt();
        	if (length < 0) {
                throw new IOException("Geçersiz veri uzunluğu: " + length);
            }

            byte[] bytes = inStream.readNBytes(length);
            
            if (bytes.length != length) {
            	throw new EOFException("Dosya beklenenden erken bitti.");
            }
        	
        	node.loadNodeData(Tag.Compound.fromBytes(bytes));
        }
        
        // Çocukları recursive yükle
        for (int i = 0; i < childCount; i++) {
            Node child = loadNode(inStream, ver);
            node.addChild(child); // ya da node.children.add(child)
        }
        
        return node;
    }
	
	public static void saveNode(Node current, DataOutputStream outStream) throws IOException {
		List<Node> filteredChildren = current.children.stream()
	            .filter(child -> child.isArchivable())
	            .toList();
		
    	outStream.writeUTF(current.getClass().getName());
    	outStream.writeInt(filteredChildren.size());
    	current.saveNodeData(outStream);
    	
    	var compound = new Tag.Compound();
    	current.saveNodeData(compound);
    	
    	byte[] bytes = compound.toBytes();
    	outStream.writeInt(bytes.length);
    	outStream.write(bytes);
    	
    	for (Node node : filteredChildren) {
    		saveNode(node, outStream);
    	}
    }

	// --- Lifecycle Hooks (3. Madde) ---
    // Alt sınıflar isterse bunları override edebilir
    protected void onAdded() {} 
    protected void onRemoved() {}
    protected void reloadNode() {}
    protected void dispose() {}
    
    public Node copyNoNetId() {
    	var copied = this.copy();
    	copied.netId = UUID.randomUUID();
    	
    	return copied;
    }
    
    public Node copy() {
    	if (!isArchivable())
    		return null;
    	
        try {
            // 1. Yüzeysel kopya
            Node newNode = (Node) super.clone();

            // 2. Parent bağını kopar
            newNode.parent = null;
            newNode.children = new ObservableList<>();
            newNode.invalidateSettings();
            
            // Şimdi orijinal liste (this.children) hala dolu, güvenle dönebiliriz:
            for (Node child : this.children) {
            	if (!child.isArchivable())
            		continue;
            	
                newNode.addChild(child.copy()); 
            }

            return newNode;
        } catch (CloneNotSupportedException e) {
            e.printStackTrace();
            return null;
        }
    }

	@Override
	public String toString() {
		return "[" + this.getName() + "]";
	}
}
