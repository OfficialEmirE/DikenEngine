package me.ramazanenescik04.diken.studio;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLayeredPane;
import javax.swing.JMenuBar;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.ButtonGroup;
import javax.swing.ImageIcon;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.UndoManager;

import bibliothek.gui.dock.common.CControl;
import bibliothek.gui.dock.common.CGrid;
import bibliothek.gui.dock.common.event.CDockableStateListener;
import bibliothek.gui.dock.common.intern.CDockable;
import bibliothek.gui.dock.common.intern.DefaultCDockable;
import bibliothek.gui.dock.common.mode.ExtendedMode;
import bibliothek.gui.dock.common.theme.ThemeMap;
import me.ramazanenescik04.diken.Config;
import me.ramazanenescik04.diken.CrashDialog;
import me.ramazanenescik04.diken.DikenEngine;
import me.ramazanenescik04.diken.game.Instance;
import me.ramazanenescik04.diken.game.Node;
import me.ramazanenescik04.diken.game.World;
import me.ramazanenescik04.diken.gui.UDim2;
import me.ramazanenescik04.diken.gui.component.GuiComponent;
import me.ramazanenescik04.diken.gui.component.Panel;
import me.ramazanenescik04.diken.game.event.Event;
import me.ramazanenescik04.diken.game.nodes.Decal;
import me.ramazanenescik04.diken.game.nodes.Folder;
import me.ramazanenescik04.diken.game.nodes.Part;
import me.ramazanenescik04.diken.game.nodes.Sky;
import me.ramazanenescik04.diken.game.services.AbstractService;
import me.ramazanenescik04.diken.game.services.Lighting;
import me.ramazanenescik04.diken.gui.hitbox.Hitbox;
import me.ramazanenescik04.diken.input.IInputListener;
import me.ramazanenescik04.diken.input.InputHandler;
import me.ramazanenescik04.diken.language.Lang;
import me.ramazanenescik04.diken.plugin.Plugin;
import me.ramazanenescik04.diken.plugin.PluginManager;
import me.ramazanenescik04.diken.renderer.RendererPanel;
import me.ramazanenescik04.diken.resource.ArrayBitmap;
import me.ramazanenescik04.diken.resource.Bitmap;
import me.ramazanenescik04.diken.resource.IOResource;
import me.ramazanenescik04.diken.resource.ResourceLocator;
import me.ramazanenescik04.diken.scripting.Script;
import me.ramazanenescik04.diken.studio.builders.Menubar;
import me.ramazanenescik04.diken.studio.builders.Toolbar;
import me.ramazanenescik04.diken.studio.dialog.AboutWindow;
import me.ramazanenescik04.diken.studio.dialog.SettingsDialog;
import me.ramazanenescik04.diken.studio.dialog.ThreadInfoDialog;
import me.ramazanenescik04.diken.studio.dockables.*;
import me.ramazanenescik04.diken.studio.editors.GamePreview;
import me.ramazanenescik04.diken.studio.editors.ObjectBrowserPanel;
import me.ramazanenescik04.diken.studio.editors.PluginManagerPanel;
import me.ramazanenescik04.diken.studio.editors.ScriptEditor;
import me.ramazanenescik04.diken.tools.Utils;

public final class StudioPanel extends JPanel implements IInputListener {
	private static final long serialVersionUID = 1L;

	private JFrame engineWindow;
	private RendererPanel gamePanel;
	private DikenEngine engine;
	public NotificationHelper notificationHelper;
	
	private JToolBar toolBar;
	private JMenuBar menuBar;
	
	CControl control;
	private File layoutFile = new File(Config.defaultConfigFile.getParentFile(), "layout.dat");
	private File selectedWorldFile;
	
	private World editWorld;
	
	public final Event generatingToolbar = new Event();
	public final Event generatingMenubar = new Event();
	
	public EditorTabPanel scriptTabPanel;
	public ExplorerPanel explorerPanel;
	public PropertiesPanel propertiesPanel;
	public ConsolePanel consolePanel;
	public BasicObjectsPanel objectsPanel;
	public ResourcesPanel resourcesPanel;
	public ToolboxPanel toolboxPanel;
	
	public int selectionColor = 0xff33aaff;
	public int handleColor = 0xffffffff;
	public int handleSize = 6;
	public int gridColor = 0xff2f4752;
	
	private Consumer<World> newWorldListener;
	
	private EditorTool activeTool = EditorTool.SELECT;
	private int gridSize = 16;
	
	private boolean inputRegistered;
	private boolean dragging;
	private final UndoManager undoManager = new UndoManager();
	
	private Point dragStartWorld = new Point();
	private Point dragStartScreen = new Point();
	
	private volatile List<Node> selectedEditorNodes = new ArrayList<>();
	private Map<Instance, Point> dragStartLocations = new HashMap<>();
	private Map<Instance, Dimension> dragStartSizes = new HashMap<>();
	private Map<GuiComponent, UDim2> dragStartGuiPositions = new HashMap<>();
	private Map<GuiComponent, UDim2> dragStartGuiSizes = new HashMap<>();
	private Map<GuiComponent, Dimension> dragStartGuiBounds = new HashMap<>();
	
	private boolean isPlayTestMode;
	boolean drawGrid;
	
	private enum EditorTool {
		SELECT,
		MOVE,
		SCALE
	}

	public StudioPanel(JFrame window, RendererPanel gamePanel, DikenEngine engine) {
		super(new BorderLayout());
		
		Objects.requireNonNull(window);
		Objects.requireNonNull(gamePanel);
		
		this.engineWindow = window;
		this.gamePanel = gamePanel;
		this.engine = Objects.requireNonNullElse(engine, DikenEngine.getEngine());
		
		init();
	}
	
	public void setNewWorldListener(Consumer<World> c) {
		this.newWorldListener = c;
	}
	
	public void init() {
		JPopupMenu.setDefaultLightWeightPopupEnabled(false);
		ToolTipManager.sharedInstance().setLightWeightPopupEnabled(false);
		
		var layeredPane = new JLayeredPane();
		layeredPane.setLayout(null);
		layeredPane.setPreferredSize(new Dimension(1280, 706));
		
		layeredPane.add(this, JLayeredPane.DEFAULT_LAYER);
		layeredPane.addComponentListener(new java.awt.event.ComponentAdapter() {
			@Override
			public void componentResized(java.awt.event.ComponentEvent e) {
				setBounds(0, 0, layeredPane.getWidth(), layeredPane.getHeight());
			}
		});
		setBounds(0, 0, 1280, 706);
		engineWindow.setContentPane(layeredPane);
		
		notificationHelper = new NotificationHelper(layeredPane);
		
		editWorld = new World("");
		
		control = new CControl();
		control.setTheme(ThemeMap.KEY_ECLIPSE_THEME);
		this.add(control.getContentArea(), BorderLayout.CENTER);
		setPreferredSize(new Dimension(1280, 706));

		explorerPanel = new ExplorerPanel(editWorld);
		explorerPanel.setEditRecorder(undoManager::addEdit);
		propertiesPanel = new PropertiesPanel(explorerPanel, engineWindow);
		consolePanel = new ConsolePanel();
		objectsPanel = new BasicObjectsPanel(explorerPanel::addNodeToSelected);
		scriptTabPanel = new EditorTabPanel();
		scriptTabPanel.openEditor(new GamePreview(gamePanel, notificationHelper));
		resourcesPanel = new ResourcesPanel(editWorld, scriptTabPanel, engineWindow);
		toolboxPanel = new ToolboxPanel(editWorld, engineWindow, explorerPanel);
		explorerPanel.addSelectedNodeListener(new ExplorerPanel.SelectedNodeListener() {
			@Override
			public void onSelectedNode(Node node) {}

			@Override
			public void onSelectedNodes(List<Node> nodes) {
				selectedEditorNodes = new ArrayList<>(nodes);
			}
		});
		explorerPanel.addNodeOpenListener(node -> {
			if (node instanceof Script script) {
				var scriptEditor = new ScriptEditor(script);
				scriptTabPanel.openEditor(scriptEditor);
				
				script.OnDestroy.Connect(_ -> scriptTabPanel.removeEditor(scriptEditor));
			}
		});
		
		System.gc(); // Eski Dünyayı yok et
		
		CGrid grid = new CGrid(control);
        grid.add(1, 0, 3, 3, scriptTabPanel.getDockable());
        grid.add(1, 3, 2, 1, consolePanel.getDockable());
        grid.add(4, 0, 1, 2, explorerPanel.getDockable());
        grid.add(4, 2, 1, 2, propertiesPanel.getDockable());
        grid.add(0, 0, 1, 4, objectsPanel.getDockable(), toolboxPanel.getDockable());
        grid.add(0, 4, 1, 2, resourcesPanel.getDockable());
        objectsPanel.requestFocus();

        control.getContentArea().deploy(grid);
        
        try {
        	if (!layoutFile.exists()) {
        		layoutFile.getParentFile().mkdir();
        	} else {
        		control.read(layoutFile);	
        	}
		} catch (IOException e) {
			e.printStackTrace();
		}
        
        JPanel panel = new JPanel();
		add(panel, BorderLayout.NORTH);
		panel.setLayout(new BorderLayout(0, 0));
		
		toolBar = generateToolbar(false);
		toolBar.setBackground(new Color(82, 82, 82));
		panel.add(toolBar, BorderLayout.SOUTH);

		menuBar = generateMenuBar(false);
		panel.add(menuBar, BorderLayout.NORTH);	
		
		StudioUtils.init(this, engine, engineWindow);
		SettingsManager.load();
		
		PluginManager.instance.allPluginsLoaded.Connect(_ -> {
		    SwingUtilities.invokeLater(() -> {
		        try {
		            panel.remove(toolBar);
		            panel.remove(menuBar);

		            toolBar = generateToolbar(true);
		            toolBar.setBackground(new Color(82, 82, 82));
		            panel.add(toolBar, BorderLayout.SOUTH);

		            menuBar = generateMenuBar(true);
		            panel.add(menuBar, BorderLayout.NORTH);

		            panel.revalidate();
		            panel.repaint();
		        } catch (Exception e) {
		            e.printStackTrace();
		        }
		    });
		});
	}
	
	public void loadWorld(World world) {
		this.editWorld = world;
		undoManager.discardAllEdits();
		this.engine.setWorld(world);
		this.selectedEditorNodes = new ArrayList<>();
		
		this.explorerPanel.reloadWorld(world);
		this.resourcesPanel.reloadWorld(world);
		this.scriptTabPanel.reloadWorld(world, false);
		this.toolboxPanel.reloadWorld(world);
		StudioUtils.reloadGameSettings(world);
		
		System.gc();
	}
	
	public void startPlayTest() {
		if (isPlayTestMode)
			return;
		
		var world = this.editWorld.copy();
		this.engine.setWorld(world);
		world.getRunService().run();
		world.getCamera().reset();
		world.getCamera().setZoom(1.0f);
		this.selectedEditorNodes = new ArrayList<>();
		
		this.explorerPanel.reloadWorld(world);
		this.resourcesPanel.reloadWorld(world);
		this.scriptTabPanel.reloadWorld(world, true);
		this.toolboxPanel.reloadWorld(world);
		
		this.isPlayTestMode = true;
		PluginManager.instance.getPlugins().forEach(e -> {
			if (e.isEnabled())
				e.playTestMode(true);
		});
	}
	
	public void stopPlayTest() {
		if (!isPlayTestMode)
			return;
		
		this.engine.getWorld().getRunService().stop();
		var world = this.editWorld;
		this.engine.setWorld(world);
		this.selectedEditorNodes = new ArrayList<>();
		
		this.explorerPanel.reloadWorld(world);
		this.resourcesPanel.reloadWorld(world);
		this.scriptTabPanel.reloadWorld(world, false);
		
		this.isPlayTestMode = false;
		PluginManager.instance.getPlugins().forEach(e -> {
			if (e.isEnabled())
				e.playTestMode(false);
		});
	}

	public void stop() {
		String worldName = this.editWorld.getRoot().getName();
		if (selectedWorldFile == null) {
			worldName = "*" + worldName;
		}
		
		int saveWorld = JOptionPane.showConfirmDialog(engineWindow, Lang.get("studio.exitWarning", worldName));
		
		if (saveWorld == JOptionPane.YES_OPTION) {
			saveWorld(false);
		} else if (saveWorld == JOptionPane.CANCEL_OPTION) {
			return;
		}
		
		try {
			control.write(layoutFile);
		} catch (IOException e) {
			e.printStackTrace();
		}
		
		engine.stop();
		SettingsManager.save();
	}
	
	public void tick() {
		registerInputListenerIfNeeded();
		
		boolean ctrl = engine.input.isKeyDown(KeyEvent.VK_CONTROL);
		
		if (!isPlayTestMode && !ctrl && engine.input.isMouseOnScreen()) {
			if (engine.input.isKeyDown(StudioUtils.keyMapList.get("goForward"))) {
				editWorld.getCamera().addY(-2);
			}
			
			if (engine.input.isKeyDown(StudioUtils.keyMapList.get("goLeft"))) {
				editWorld.getCamera().addX(-2);
			}
			
			if (engine.input.isKeyDown(StudioUtils.keyMapList.get("goBack"))) {
				editWorld.getCamera().addY(+2);
			}
			
			if (engine.input.isKeyDown(StudioUtils.keyMapList.get("goRight"))) {
				editWorld.getCamera().addX(2);
			}
		}
	}
	
	private void registerInputListenerIfNeeded() {
		if (!inputRegistered && engine.input != null) {
			engine.input.addListener(this);
			inputRegistered = true;
		}
	}
	
	@Override
	public void keyHandled(int inputMode, int key, char character) {
		if (inputMode == InputHandler.INPUT_PRESSED && !isPlayTestMode) {
			boolean ctrl = engine.input.isKeyDown(KeyEvent.VK_CONTROL);
			if (ctrl && key == KeyEvent.VK_Z) {
				undo();
				return;
			}
			if (ctrl && key == KeyEvent.VK_Y) {
				redo();
				return;
			}

			if (key == StudioUtils.keyMapList.get("goInstance")) {
				int x = 0, y = 0, i = 0;
				for (Node node : selectedEditorNodes) {
					if (!(node instanceof Instance instance)) continue;
					
					x += instance.getGlobalX();
					y += instance.getGlobalY();
					i++;
				}
				
				if (x == 0) x = 1; 
				if (y == 0) y = 1;
				
				this.editWorld.getCamera().setX((x / i) - (this.engine.getScaledWidth() / 2));
				this.editWorld.getCamera().setY((y / i) - (this.engine.getScaledHeight() / 2));
				return;
			}
			
			explorerPanel.keyPressed(ctrl, key, character);
		}
	}
	
	@Override
	public void mouseHandled(int inputMode, int x, int y, int clicked) {
		if (editWorld.getRunService().isRunning()) return;
		
		if (inputMode == InputHandler.INPUT_PRESSED && clicked == 0) {
			handleEditorMousePressed(x, y);
		} else if (inputMode == InputHandler.INPUT_REPEATED && clicked == 0) {
			handleEditorMouseDragged(x, y);
		} else if (inputMode == InputHandler.INPUT_RELEASED) {
			handleEditorMouseReleased();
		}
		
		if (inputMode == InputHandler.INPUT_WHEEL) {
			handleMouseWheelZoom(x, y, clicked);
		}
	}
	
	private void handleMouseWheelZoom(int x, int y, int clicked) {
		if (clicked == 0) return;
		
		float zoom = editWorld.getCamera().getZoom();
		var focusPoint = screenToWorldPoint(x, y);
		float targetZoom = Math.max(0.25f, Math.min(4.0f, zoom + (-clicked * 0.5f)));
		if (Math.abs(targetZoom - zoom) < 0.0001f) {
			return;
		}
		
		zoom = targetZoom;
		editWorld.getCamera().setZoom(zoom);
		
		editWorld.getCamera().setX(Math.round(focusPoint.x - (x / zoom)));
		editWorld.getCamera().setY(Math.round(focusPoint.y - (y / zoom)));
	}

	private void handleEditorMousePressed(int screenX, int screenY) {
		boolean altPicking = engine.input != null && engine.input.isKeyDown(KeyEvent.VK_ALT);
		GuiComponent guiHandle = findGuiScaleHandleAtScreen(screenX, screenY);
		Instance handleInstance = findScaleHandleAtScreen(screenX, screenY);
		Node clickedNode = guiHandle != null ? guiHandle
				: handleInstance != null ? handleInstance
				: findGuiComponentAtScreen(screenX, screenY);
		if (clickedNode == null) {
			if (altPicking) {
				Instance selectedInstance = selectedEditorNodes.stream().filter(Instance.class::isInstance)
					.map(Instance.class::cast).findFirst().orElse(null);
				clickedNode = findDescendantInstanceAtScreen(screenX, screenY, selectedInstance);
			}
			if (clickedNode == null) clickedNode = findInstanceAtScreen(screenX, screenY);
		}

		if (clickedNode != null && !selectedEditorNodes.contains(clickedNode)) {
			explorerPanel.selectNode(clickedNode);
		}
		if (altPicking) { dragging = false; return; }
		
		if (clickedNode == null || activeTool == EditorTool.SELECT) {
			dragging = false;
			return;
		}
		
		if (activeTool == EditorTool.SCALE && guiHandle == null && handleInstance == null) {
			dragging = false;
			return;
		}
		
		dragging = true;
		dragStartWorld = screenToWorldPoint(screenX, screenY);
		dragStartScreen = new Point(screenX, screenY);
		dragStartLocations.clear();
		dragStartSizes.clear();
		dragStartGuiPositions.clear();
		dragStartGuiSizes.clear();
		dragStartGuiBounds.clear();
		
		for (Node selectedNode : explorerPanel.getSelectedNodes()) {
			if (selectedNode instanceof Instance instance) {
				dragStartLocations.put(instance, new Point(instance.getX(), instance.getY()));
				
				if (instance.hasAABB()) {
					dragStartSizes.put(instance, new Dimension(instance.getAABBWidth(), instance.getAABBHeight()));
				}
			} else if (selectedNode instanceof GuiComponent component) {
				dragStartGuiPositions.put(component, copyUDim2(component.getPosition()));
				dragStartGuiSizes.put(component, copyUDim2(component.getSize()));
				var bounds = component.getAbsoluteBounds();
				dragStartGuiBounds.put(component, new Dimension(bounds.getWidth(), bounds.getHeight()));
			}
		}
	}
	
	private void handleEditorMouseDragged(int screenX, int screenY) {
		if (!dragging) return;
		
		Point currentWorld = screenToWorldPoint(screenX, screenY);
		int deltaX = currentWorld.x - dragStartWorld.x;
		int deltaY = currentWorld.y - dragStartWorld.y;
		int guiDeltaX = screenX - dragStartScreen.x;
		int guiDeltaY = screenY - dragStartScreen.y;
		
		if (activeTool == EditorTool.MOVE) {
			for (var entry : dragStartLocations.entrySet()) {
				Instance instance = entry.getKey();
				Point start = entry.getValue();
				instance.setLocation(snapValue(start.x + deltaX), snapValue(start.y + deltaY));
			}
			for (var entry : dragStartGuiPositions.entrySet()) {
				GuiComponent component = entry.getKey();
				UDim2 start = entry.getValue();
				component.setPosition(new UDim2(start.x.scale, start.x.offset + snapValue(guiDeltaX),
						start.y.scale, start.y.offset + snapValue(guiDeltaY)));
			}
		} else if (activeTool == EditorTool.SCALE) {
			for (var entry : dragStartSizes.entrySet()) {
				Instance instance = entry.getKey();
				Dimension start = entry.getValue();
				instance.setAABBSize(snapSize(start.width + deltaX), snapSize(start.height + deltaY));
			}
			for (var entry : dragStartGuiSizes.entrySet()) {
				GuiComponent component = entry.getKey();
				UDim2 start = entry.getValue();
				Dimension bounds = dragStartGuiBounds.get(component);
				int width = snapSize(bounds.width + guiDeltaX);
				int height = snapSize(bounds.height + guiDeltaY);
				component.setSize(new UDim2(start.x.scale, start.x.offset + width - bounds.width,
						start.y.scale, start.y.offset + height - bounds.height));
			}
		}
	}
	
	private void handleEditorMouseReleased() {
		if (!dragging) return;
		
		dragging = false;
		if (activeTool == EditorTool.MOVE) {
			var before = new HashMap<>(dragStartLocations);
			var after = new HashMap<Instance, Point>();
			for (Instance instance : before.keySet()) {
				after.put(instance, new Point(instance.getX(), instance.getY()));
			}
			addInstanceEdit("Move", before, after, (instance, value) -> instance.setLocation(value.x, value.y));
		} else if (activeTool == EditorTool.SCALE) {
			var before = new HashMap<>(dragStartSizes);
			var after = new HashMap<Instance, Dimension>();
			for (Instance instance : before.keySet()) {
				after.put(instance, new Dimension(instance.getAABBWidth(), instance.getAABBHeight()));
			}
			addInstanceEdit("Scale", before, after, (instance, value) -> instance.setAABBSize(value.width, value.height));
		}
		if (activeTool == EditorTool.MOVE && !dragStartGuiPositions.isEmpty()) {
			var before = copyGuiValueMap(dragStartGuiPositions);
			var after = new HashMap<GuiComponent, UDim2>();
			before.keySet().forEach(component -> after.put(component, copyUDim2(component.getPosition())));
			addGuiComponentEdit("Move GUI", before, after, GuiComponent::setPosition);
		} else if (activeTool == EditorTool.SCALE && !dragStartGuiSizes.isEmpty()) {
			var before = copyGuiValueMap(dragStartGuiSizes);
			var after = new HashMap<GuiComponent, UDim2>();
			before.keySet().forEach(component -> after.put(component, copyUDim2(component.getSize())));
			addGuiComponentEdit("Scale GUI", before, after, GuiComponent::setSize);
		}
		dragStartLocations.clear();
		dragStartSizes.clear();
		dragStartGuiPositions.clear();
		dragStartGuiSizes.clear();
		dragStartGuiBounds.clear();
		explorerPanel.refreshSelection();
	}
	
	private Instance findInstanceAtScreen(int screenX, int screenY) {
		Point worldPoint = screenToWorldPoint(screenX, screenY);
		Instance selected = null;
		
		List<Node> allNodes = editWorld.getAllNodes();
		for (Node node : allNodes) {
			if (!(node instanceof Instance instance)) continue;
			
			Hitbox globalBox = instance.getGlobalAABB();
			if (globalBox == null || !globalBox.contains(worldPoint.x, worldPoint.y)) continue;
			
			if (selected == null || instance.getZIndex() >= selected.getZIndex()) {
				selected = instance;
			}
		}
		
		return selected;
	}

	private Instance findDescendantInstanceAtScreen(int screenX, int screenY, Instance ancestor) {
		if (ancestor == null) return null;
		Point worldPoint = screenToWorldPoint(screenX, screenY);
		Instance selected = null;
		int selectedDepth = Integer.MAX_VALUE;
		for (Node node : editWorld.getAllNodes()) {
			if (!(node instanceof Instance instance) || !instance.isDescendantOf(ancestor)) continue;
			Hitbox box = instance.getGlobalAABB();
			if (box == null || !box.contains(worldPoint.x, worldPoint.y)) continue;
			int depth = getNodeDepth(instance);
			if (selected == null || depth < selectedDepth || (depth == selectedDepth && instance.getZIndex() >= selected.getZIndex())) {
				selected = instance;
				selectedDepth = depth;
			}
		}
		return selected;
	}

	private GuiComponent findGuiComponentAtScreen(int screenX, int screenY) {
		GuiComponent selected = null;
		int selectedDepth = -1;
		for (Node node : editWorld.getAllNodes()) {
			if (!(node instanceof GuiComponent component) || !isGuiComponentVisible(component)) continue;
			if (!component.getAbsoluteBounds().contains(screenX, screenY)
					|| !isInsideGuiClips(component, screenX, screenY)) continue;
			int depth = getNodeDepth(component);
			if (selected == null || depth > selectedDepth
					|| (depth == selectedDepth && component.getZIndex() >= selected.getZIndex())) {
				selected = component;
				selectedDepth = depth;
			}
		}
		return selected;
	}

	private int getNodeDepth(Node node) {
		int depth = 0;
		for (; node != null; node = node.getParent()) depth++;
		return depth;
	}

	private boolean isGuiComponentVisible(GuiComponent component) {
		for (Node node = component; node != null; node = node.getParent()) {
			if (node instanceof GuiComponent guiComponent && !guiComponent.isVisible()) return false;
		}
		return true;
	}

	private boolean isInsideGuiClips(GuiComponent component, int screenX, int screenY) {
		for (Node node = component.getParent(); node != null; node = node.getParent()) {
			if (node instanceof Panel panel && panel.isClipsDescendants()
					&& !panel.getAbsoluteBounds().contains(screenX, screenY)) return false;
		}
		return true;
	}
	
	private Instance findScaleHandleAtScreen(int screenX, int screenY) {
		if (activeTool != EditorTool.SCALE) return null;
		
		for (Node node : selectedEditorNodes) {
			if (node instanceof Instance instance && isInScaleHandle(instance, screenX, screenY)) {
				return instance;
			}
		}
		
		return null;
	}

	private GuiComponent findGuiScaleHandleAtScreen(int screenX, int screenY) {
		if (activeTool != EditorTool.SCALE) return null;
		for (Node node : selectedEditorNodes) {
			if (node instanceof GuiComponent component && isInGuiScaleHandle(component, screenX, screenY)) {
				return component;
			}
		}
		return null;
	}

	private boolean isInGuiScaleHandle(GuiComponent component, int screenX, int screenY) {
		var bounds = component.getAbsoluteBounds();
		int x = bounds.getX() + bounds.getWidth() - 1;
		int y = bounds.getY() + bounds.getHeight() - 1;
		int halfHandle = handleSize / 2;
		return screenX >= x - halfHandle && screenX <= x + halfHandle
				&& screenY >= y - halfHandle && screenY <= y + halfHandle;
	}

	private static UDim2 copyUDim2(UDim2 value) {
		return new UDim2(value.x.scale, value.x.offset, value.y.scale, value.y.offset);
	}

	private static Map<GuiComponent, UDim2> copyGuiValueMap(Map<GuiComponent, UDim2> values) {
		var copy = new HashMap<GuiComponent, UDim2>();
		values.forEach((component, value) -> copy.put(component, copyUDim2(value)));
		return copy;
	}

	private static boolean sameGuiValues(Map<GuiComponent, UDim2> first, Map<GuiComponent, UDim2> second) {
		if (!first.keySet().equals(second.keySet())) return false;
		for (GuiComponent component : first.keySet()) {
			UDim2 a = first.get(component);
			UDim2 b = second.get(component);
			if (Double.compare(a.x.scale, b.x.scale) != 0 || a.x.offset != b.x.offset
					|| Double.compare(a.y.scale, b.y.scale) != 0 || a.y.offset != b.y.offset) return false;
		}
		return true;
	}
	
	private boolean isInScaleHandle(Instance instance, int screenX, int screenY) {
		Hitbox globalBox = instance.getGlobalAABB();
		if (globalBox == null) return false;
		
		var bottomRight = editWorld.worldToScreen(globalBox.getX() + globalBox.getWidth() - 1, globalBox.getY() + globalBox.getHeight() - 1);
		int x = Math.round(bottomRight.x);
		int y = Math.round(bottomRight.y);
		int halfHandle = handleSize / 2;
		
		return screenX >= x - halfHandle && screenX <= x + halfHandle
				&& screenY >= y - halfHandle && screenY <= y + halfHandle;
	}
	
	private Point screenToWorldPoint(int screenX, int screenY) {
		var worldPoint = editWorld.screenToWorld(screenX, screenY);
		return new Point(Math.round(worldPoint.x), Math.round(worldPoint.y));
	}
	
	private int snapValue(int value) {
		if (gridSize <= 0) return value;
		return Math.round((float) value / gridSize) * gridSize;
	}
	
	private int snapSize(int value) {
		if (gridSize <= 0) return Math.max(1, value);
		return Math.max(gridSize, snapValue(value));
	}
	
	public void renderOverlay(Bitmap bitmap) {
		if (isPlayTestMode || explorerPanel == null) return;
		
		if (drawGrid) {
			drawGridOverlay(bitmap);
		}
		
		for (Node node : selectedEditorNodes) {
			if (node instanceof Instance instance) {
				drawSelectionOverlay(bitmap, instance);
			} else if (node instanceof GuiComponent component && isGuiComponentVisible(component)) {
				drawGuiSelectionOverlay(bitmap, component);
			}
		}
	}

	private void drawGuiSelectionOverlay(Bitmap bitmap, GuiComponent component) {
		var bounds = component.getAbsoluteBounds();
		int x0 = bounds.getX();
		int y0 = bounds.getY();
		int x1 = x0 + bounds.getWidth() - 1;
		int y1 = y0 + bounds.getHeight() - 1;
		bitmap.box(x0, y0, x1, y1, selectionColor);

		if (activeTool == EditorTool.SCALE) {
			int halfHandle = handleSize / 2;
			bitmap.fill(x1 - halfHandle, y1 - halfHandle, x1 + halfHandle, y1 + halfHandle, handleColor);
			bitmap.box(x1 - halfHandle, y1 - halfHandle, x1 + halfHandle, y1 + halfHandle, selectionColor);
		}
	}

	private void drawSelectionOverlay(Bitmap bitmap, Instance instance) {
		Hitbox globalBox = instance.getGlobalAABB();
		if (globalBox == null) return;
		
		var topLeft = editWorld.worldToScreen(globalBox.getX(), globalBox.getY());
		var bottomRight = editWorld.worldToScreen(globalBox.getX() + globalBox.getWidth(), globalBox.getY() + globalBox.getHeight());
		int x0 = Math.round(topLeft.x);
		int y0 = Math.round(topLeft.y);
		int x1 = Math.round(bottomRight.x);
		int y1 = Math.round(bottomRight.y);
		
		bitmap.box(x0, y0, x1, y1, selectionColor);
		
		if (activeTool == EditorTool.SCALE) {
			int halfHandle = handleSize / 2;
			bitmap.fill(x1 - halfHandle, y1 - halfHandle, x1 + halfHandle, y1 + halfHandle, handleColor);
			bitmap.box(x1 - halfHandle, y1 - halfHandle, x1 + halfHandle, y1 + halfHandle, selectionColor);
		}
	}
	
	private void drawGridOverlay(Bitmap bitmap) {
		if (gridSize <= 0) return;
		
		var topLeft = editWorld.screenToWorld(0, 0);
		var bottomRight = editWorld.screenToWorld(bitmap.w, bitmap.h);
		int startX = (int) Math.floor(topLeft.x / gridSize) * gridSize;
		int startY = (int) Math.floor(topLeft.y / gridSize) * gridSize;
		
		for (int worldX = startX; worldX <= bottomRight.x; worldX += gridSize) {
			var screenPoint = editWorld.worldToScreen(worldX, topLeft.y);
			int x = Math.round(screenPoint.x);
			bitmap.drawLine(x, 0, x, bitmap.h - 1, gridColor, 1);
		}
		
		for (int worldY = startY; worldY <= bottomRight.y; worldY += gridSize) {
			var screenPoint = editWorld.worldToScreen(topLeft.x, worldY);
			int y = Math.round(screenPoint.y);
			bitmap.drawLine(0, y, bitmap.w - 1, y, gridColor, 1);
		}
	}
	
	public void newWorld() {		
		var newWorld = new World("Untitled World");
		
		Lighting lighting = newWorld.getService("Lighting");
		Sky sky = new Sky(0xffffffff);
		sky.setTexture("sky");
		
		lighting.addChild(sky);
		lighting.setSky(sky);
		
		this.selectedWorldFile = null;
		
		try {
			if (this.newWorldListener != null)
				newWorldListener.accept(newWorld);
		} finally {
			loadWorld(newWorld);
		}
	}
	
	public void loadWorld() {
		JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle(Lang.get("studio.loadWorldDialog"));
		fileChooser.setFileFilter(new FileNameExtensionFilter("DikenEngine World File", "dwf"));

        int result = fileChooser.showOpenDialog(engineWindow);
        if (result != JFileChooser.APPROVE_OPTION) return;

        File selectedFile = fileChooser.getSelectedFile();
        
        try {
			loadWorld(World.loadWorld(selectedFile));
			
			this.selectedWorldFile = selectedFile;
		} catch (IOException | ReflectiveOperationException e) {
			CrashDialog.crash(engineWindow, e, "studio.error.loadWorldDialog");
		}
	}
	
	public void saveWorld(boolean openFileChooser) {
		File selectedFile = this.selectedWorldFile;
		
		if (this.selectedWorldFile == null || openFileChooser) {
			JFileChooser fileChooser = new JFileChooser();
			fileChooser.setDialogTitle(Lang.get("studio.saveWorldDialog"));
			fileChooser.setFileFilter(new FileNameExtensionFilter("DikenEngine World File", "dwf"));

        	int result = fileChooser.showSaveDialog(engineWindow);
        	if (result != JFileChooser.APPROVE_OPTION) return;

        	selectedFile = fileChooser.getSelectedFile();
        	
        	if (!selectedFile.getName().endsWith(".dwf")) {
        		selectedFile = new File(selectedFile.getAbsolutePath() + ".dwf");
        	}
		}
        
        try {
			World.saveWorld(editWorld, selectedFile);
			
			this.selectedWorldFile = selectedFile;
		} catch (IOException e) {
			CrashDialog.crash(engineWindow, e, "studio.error.saveWorldDialog");
		}
	}
	
	private JToolBar generateToolbar(boolean pluginMode) {
		var toolbarBuilder = new Toolbar.Builder();
		
		// File Manager
		var basicFileToolbar = toolbarBuilder.create("BasicFileTools");
		
		toolbarBuilder.addButton(basicFileToolbar, "newWorld", 10, 0, "studio.toolbar.newWorld", this::newWorld);
		toolbarBuilder.addButton(basicFileToolbar, "loadWorld", 9, 0, "studio.toolbar.loadWorld", this::loadWorld);
		toolbarBuilder.addButton(basicFileToolbar, "saveWorld", 8, 0, "studio.toolbar.saveWorld", () -> this.saveWorld(false));
		
		var undoRedoToolbar = toolbarBuilder.create("UndoRedoTools");
		toolbarBuilder.addButton(undoRedoToolbar, "undo", 0, 14, "studio.toolbar.undo", this::undo);
		toolbarBuilder.addButton(undoRedoToolbar, "redo", 1, 14, "studio.toolbar.redo", this::redo);
		
		var playTestButtons = toolbarBuilder.create("PlayTestTools");
		
		toolbarBuilder.addButton(playTestButtons, "startPlayTest", 3, 0, "studio.toolbar.startPlayTest", this::startPlayTest);
		toolbarBuilder.addButton(playTestButtons, "stopPlayTest", 13, 0, "studio.toolbar.stopPlayTest", this::stopPlayTest);
		
		var instanceMovementTools = toolbarBuilder.create("InstanceMovementTools");
		addMovementTools(instanceMovementTools);
		
		toolbarBuilder.addButton(instanceMovementTools, "deletePart", 0, 0, "studio.toolbar.deletePart", () -> {
			deleteSelectedNodes();
		});
		
		var gridTools = toolbarBuilder.create("GridTools");
		addGridButtons(gridTools);
		
		var basicObjectTools = toolbarBuilder.create("BasicObjectTools");
		
		toolbarBuilder.addButton(basicObjectTools, "createPart", 0, 1, "studio.toolbar.createPart",
				() -> explorerPanel.addNodeToSelected(new Part()));
		toolbarBuilder.addButton(basicObjectTools, "createDecal", 1, 1, "studio.toolbar.createDecal",
				() -> explorerPanel.addNodeToSelected(new Decal()));
		toolbarBuilder.addButton(basicObjectTools, "createFolder", 6, 1, "studio.toolbar.createFolder",
				() -> explorerPanel.addNodeToSelected(new Folder()));
		
		if (pluginMode) {
			for (Plugin plugin : PluginManager.instance.getPlugins()) {
				plugin.generateToolbar(toolbarBuilder);
			}
		}
		
		return toolbarBuilder.convert();
	}
	
	private void addMovementTools(Toolbar toolbar) {
		ButtonGroup gridGroup = new ButtonGroup();
		
		var selectPart = createMovementButton(4, 0, "studio.toolbar.selectPart", EditorTool.SELECT);
		var movePart = createMovementButton(5, 0, "studio.toolbar.movePart", EditorTool.MOVE);
		var scalePart = createMovementButton(6, 0, "studio.toolbar.scalePart", EditorTool.SCALE);
		
		selectPart.setSelected(true);
		
		gridGroup.add(selectPart);
		gridGroup.add(movePart);
		gridGroup.add(scalePart);
		
		toolbar.add("selectPart", selectPart);
		toolbar.add("movePart", movePart);
		toolbar.add("scalePart", scalePart);
	}
	
	private JToggleButton createMovementButton(int x, int y, String tooltip, EditorTool tool) {
		ImageIcon imageIcon;
		try {
			var image = ((ArrayBitmap) ResourceLocator.getResource("editor_icons")).getBitmap(x, y);
			imageIcon = new ImageIcon(image.toImage());
		} catch (Exception ignore) {
			imageIcon = new ImageIcon(IOResource.missingTexture.toImage());
		} 
		
		JToggleButton button = new JToggleButton();
		button.setToolTipText(tooltip);
		button.setIcon(imageIcon);
		button.addActionListener(_ -> activeTool = tool);
		return button;
	}

	private void addGridButtons(Toolbar toolbar) {
		ButtonGroup gridGroup = new ButtonGroup();
		
		JToggleButton noGridButton = createGridButton(Lang.get("studio.none"), "studio.toolbar.noGrid", 0);
		JToggleButton grid8Button = createGridButton("8", "studio.toolbar.halfGrid", 8);
		JToggleButton grid16Button = createGridButton("16", "studio.toolbar.defaultGrid", 16);
		
		grid16Button.setSelected(true);
		
		gridGroup.add(noGridButton);
		gridGroup.add(grid8Button);
		gridGroup.add(grid16Button);
		
		toolbar.add("gridNone", noGridButton);
		toolbar.add("grid8", grid8Button);
		toolbar.add("grid16", grid16Button);
	}
	
	private JToggleButton createGridButton(String text, String tooltip, int size) {
		JToggleButton button = new JToggleButton(text);
		button.setToolTipText(Lang.get(tooltip));
		button.addActionListener(_ -> gridSize = size);
		return button;
	}
	
	private JMenuBar generateMenuBar(boolean pluginMode) {
		var menubarBuilder = new Menubar.Builder();
		
		var fileMenu = menubarBuilder.newMenu("fileMenu", "studio.menubar.fileMenu");
		menubarBuilder.addMenuItem(fileMenu, "studio.menubar.new", 10, 0, this::newWorld,
				KeyStroke.getKeyStroke('N', KeyEvent.CTRL_DOWN_MASK));
		menubarBuilder.addMenuItem(fileMenu, "studio.menubar.load", 9, 0, this::loadWorld);
		menubarBuilder.addMenuItem(fileMenu, "studio.menubar.save", 8, 0, () -> this.saveWorld(false),
				KeyStroke.getKeyStroke('S', KeyEvent.CTRL_DOWN_MASK));
		menubarBuilder.addMenuItem(fileMenu, "studio.menubar.saveAs", -1, -1, () -> this.saveWorld(true));
		menubarBuilder.addMenuSeparator(fileMenu);
		var exportMenu = menubarBuilder.addMenuItem(fileMenu, "studio.menubar.export", 11, 0, () -> {});
		menubarBuilder.setButtonEnabled(fileMenu, exportMenu, false);
		menubarBuilder.addMenuSeparator(fileMenu);
		menubarBuilder.addMenuItem(fileMenu, "studio.menubar.closeApp", 0, 0, this::stop,
				KeyStroke.getKeyStroke(KeyEvent.VK_F4, KeyEvent.ALT_DOWN_MASK));
		
		var editMenu = menubarBuilder.newMenu("editMenu", "studio.menubar.editMenu");
		menubarBuilder.addMenuItem(editMenu, "studio.menubar.undo", 0, 14, this::undo,
				KeyStroke.getKeyStroke(KeyEvent.VK_Z, KeyEvent.CTRL_DOWN_MASK));
		menubarBuilder.addMenuItem(editMenu, "studio.menubar.redo", 1, 14, this::redo,
				KeyStroke.getKeyStroke(KeyEvent.VK_Y, KeyEvent.CTRL_DOWN_MASK));
		menubarBuilder.addMenuSeparator(editMenu);
		menubarBuilder.addMenuItem(editMenu, "studio.menubar.preferences", 1, 3,
				() -> new SettingsDialog(engineWindow, this).setVisible(true));
		
		var windowsMenu = menubarBuilder.newMenu("windowsMenu", "studio.menubar.windowsMenu");
		for (int i = 0; i < control.getCDockableCount(); i++) {
			var cdockable = control.getCDockable(i);
			
			if (!(cdockable instanceof DefaultCDockable c)) continue;
			
			var id = menubarBuilder.addMenuItemCheckBox(windowsMenu, c.getTitleText(), -1, -1, () -> {
				var bool = !c.isVisible();
				
				c.setVisible(bool);
				menubarBuilder.setButtonChecked(windowsMenu, c.getTitleText() + "_ID", bool);
			});
			
			c.addCDockableStateListener(new CDockableStateListener() {
				@Override
				public void extendedModeChanged(CDockable c, ExtendedMode e) {}

				@Override
				public void visibilityChanged(CDockable arg0) {
					menubarBuilder.setButtonChecked(windowsMenu, id, c.isVisible());
				}
			});
			
			menubarBuilder.setButtonChecked(windowsMenu, id, c.isVisible());
		}

		var toolsMenu = menubarBuilder.newMenu("toolsMenu", "studio.menubar.toolsMenu");
		menubarBuilder.addMenuItem(toolsMenu, "studio.menubar.runScript", 12, 1, () -> {
			explorerPanel.startPickMode(node -> {
				if (node == null) return;
				
				if (node instanceof Script script) {
					Script executeScript = (Script) script.copy();
					script.getParent().addChild(executeScript);
					executeScript.setName("[Executing] " + script.getName());
					executeScript.initialize(editWorld);
					
					explorerPanel.rebuildExplorer();
				}
			});
		});
		menubarBuilder.addMenuItem(toolsMenu, "studio.menubar.resetCamera", 13, 3, () -> editWorld.getCamera().reset());
		menubarBuilder.addMenuItem(toolsMenu, "studio.menubar.pluginManager", 6, 3, () -> scriptTabPanel.openEditor(new PluginManagerPanel()));
		menubarBuilder.addMenuSeparator(toolsMenu);
		menubarBuilder.addMenuItem(toolsMenu, "studio.menubar.gc", 5, 3, System::gc);
		menubarBuilder.addMenuItem(toolsMenu, "Thread List", 6, 3, () -> 
			new ThreadInfoDialog(engineWindow).setVisible(true));
		
		var helpMenu = menubarBuilder.newMenu("helpMenu", "studio.menubar.helpMenu");
		menubarBuilder.addMenuItem(helpMenu, "studio.about", 12, 3, () -> 
			new AboutWindow(engineWindow).setVisible(true), "DikenEngine"
		);
		menubarBuilder.addMenuSeparator(helpMenu);
		menubarBuilder.addMenuItem(helpMenu, "studio.menubar.github", -1, -1, () -> 
			Utils.openPage(URI.create("https://github.com/OfficialEmirE/DikenEngine"))
		);
		menubarBuilder.addMenuItem(helpMenu, "studio.menubar.docs", -1, -1, () -> 
			Utils.openPage(URI.create("https://github.com/OfficialEmirE/DikenEngine/blob/master/DOCS.md"))
		);
		menubarBuilder.addMenuItem(helpMenu, "studio.windows.objectBrowser", 9, 3, () -> {
			scriptTabPanel.openEditor(new ObjectBrowserPanel());
		});
		
		if (pluginMode) {
			for (Plugin plugin : PluginManager.instance.getPlugins()) {
				plugin.generateMenubar(menubarBuilder);
			}
		}
		
		return menubarBuilder.convert();
	}

	private void deleteSelectedNodes() {
		var nodes = new ArrayList<Node>();
		for (Node node : explorerPanel.getSelectedNodes()) {
			if (node == null || node instanceof AbstractService || node.getParent() == null) continue;
			if (nodes.stream().noneMatch(node::isDescendantOf)) {
				nodes.add(node);
			}
		}
		if (nodes.isEmpty()) return;

		var parents = new ArrayList<Node>();
		var indexes = new ArrayList<Integer>();
		for (Node node : nodes) {
			Node parent = node.getParent();
			parents.add(parent);
			indexes.add(parent.getChildIndex(node));
			parent.removeChild(node);
		}

		undoManager.addEdit(new AbstractUndoableEdit() {
			private static final long serialVersionUID = 1L;

			@Override
			public String getPresentationName() {
				return "Delete";
			}

			@Override
			public void undo() {
				super.undo();
				for (int i = 0; i < nodes.size(); i++) {
					parents.get(i).insertChild(indexes.get(i), nodes.get(i));
				}
				explorerPanel.rebuildExplorer();
			}

			@Override
			public void redo() {
				super.redo();
				for (Node node : nodes) {
					Node parent = node.getParent();
					if (parent != null) parent.removeChild(node);
				}
				explorerPanel.rebuildExplorer();
			}
		});

		explorerPanel.rebuildExplorer();
	}

	public void undo() {
		if (undoManager.canUndo()) {
			undoManager.undo();
		}
	}

	public void redo() {
		if (undoManager.canRedo()) {
			undoManager.redo();
		}
	}

	private <T> void addInstanceEdit(String name, Map<Instance, T> before, Map<Instance, T> after,
			InstanceValueSetter<T> setter) {
		if (before.equals(after)) return;

		undoManager.addEdit(new AbstractUndoableEdit() {
			private static final long serialVersionUID = 1L;

			@Override
			public String getPresentationName() {
				return name;
			}

			@Override
			public void undo() {
				super.undo();
				before.forEach(setter::set);
				explorerPanel.refreshSelection();
			}

			@Override
			public void redo() {
				super.redo();
				after.forEach(setter::set);
				explorerPanel.refreshSelection();
			}
		});
	}

	private void addGuiComponentEdit(String name, Map<GuiComponent, UDim2> before,
			Map<GuiComponent, UDim2> after, GuiComponentValueSetter setter) {
		if (sameGuiValues(before, after)) return;

		undoManager.addEdit(new AbstractUndoableEdit() {
			private static final long serialVersionUID = 1L;

			@Override
			public String getPresentationName() {
				return name;
			}

			@Override
			public void undo() {
				super.undo();
				before.forEach(setter::set);
				explorerPanel.refreshSelection();
			}

			@Override
			public void redo() {
				super.redo();
				after.forEach(setter::set);
				explorerPanel.refreshSelection();
			}
		});
	}

	@FunctionalInterface
	private interface InstanceValueSetter<T> {
		void set(Instance instance, T value);
	}

	@FunctionalInterface
	private interface GuiComponentValueSetter {
		void set(GuiComponent component, UDim2 value);
	}
	
	public boolean isPlayTestMode() {
		return isPlayTestMode;
	}
}
