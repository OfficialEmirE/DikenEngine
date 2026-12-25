package me.ramazanenescik04.diken.studio.editors;

import java.awt.BorderLayout;
import java.awt.Component;
import java.lang.reflect.*;
import java.util.*;

import javax.swing.DefaultListCellRenderer;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JList;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextPane;
import javax.swing.JTree;
import javax.swing.ListSelectionModel;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.TreePath;

import me.ramazanenescik04.diken.DikenEngine;
import me.ramazanenescik04.diken.game.InstanceList;
import me.ramazanenescik04.diken.game.Node;
import me.ramazanenescik04.diken.game.event.Event;
import me.ramazanenescik04.diken.game.nodes.Camera;
import me.ramazanenescik04.diken.game.services.*;
import me.ramazanenescik04.diken.game.setting.EnumSettingType;
import me.ramazanenescik04.diken.game.setting.Setting;
import me.ramazanenescik04.diken.game.setting.SettingCategory;
import me.ramazanenescik04.diken.resource.ArrayBitmap;
import me.ramazanenescik04.diken.resource.IOResource;
import me.ramazanenescik04.diken.resource.ResourceLocator;
import me.ramazanenescik04.diken.scripting.LuaDoc;
import me.ramazanenescik04.diken.scripting.LuaInit;
import me.ramazanenescik04.diken.scripting.coerce.DontCoerce;
import me.ramazanenescik04.diken.tools.PixelToColor;

public class ObjectBrowserPanel extends BaseEditor {
	private static final long serialVersionUID = 1L;
	private final JList<Class<?>> classList;
	private final JTree memberList;
    private final JTextPane docPane;
    private boolean showUnlisted = true;

    public ObjectBrowserPanel() {
    	super("studio.windows.objectBrowser");
        setLayout(new BorderLayout());

        // Sol: Class listesi
        classList = new JList<>();
        classList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        classList.setCellRenderer(new DefaultListCellRenderer() {
			@SuppressWarnings("unchecked")
			@Override
            public Component getListCellRendererComponent(JList<?> list, Object value,
                    int index, boolean isSelected, boolean hasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, hasFocus);
                Class<?> clazz = (Class<?>) value;
                setText(clazz.getSimpleName());
                
                if (clazz.isEnum()) {
                    setIcon(getEditorIcon(0, 2));
                } else if (Node.class.isAssignableFrom(clazz)) {
                	setIcon(getNodeIcon((Class<? extends Node>) clazz));
                } else {
                	setIcon(getEditorIcon(8, 1));
                }
                return this;
            }
        });

        memberList = new JTree(new DefaultMutableTreeNode("Objects"));
        memberList.setRootVisible(false);
        memberList.setShowsRootHandles(true);

        memberList.setCellRenderer(new DefaultTreeCellRenderer() {
            @SuppressWarnings("unchecked")
			@Override
            public Component getTreeCellRendererComponent(
                    JTree tree, Object value, boolean selected,
                    boolean expanded, boolean leaf, int row, boolean focus) {

                super.getTreeCellRendererComponent(
                        tree, value, selected, expanded, leaf, row, focus);

                DefaultMutableTreeNode node = (DefaultMutableTreeNode) value;
                Object object = node.getUserObject();

                if (object instanceof Class<?> clazz) {
                    setText(clazz.getSimpleName());
                    
                    if (Node.class.isAssignableFrom(clazz)) {
                    	setIcon(getNodeIcon((Class<? extends Node>) clazz));
                    } else {
                    	setIcon(getEditorIcon(8, 1));
                    }
                } else if (object instanceof Method m) {
                	setText(m.getName() +
                            (isOverridden(m) ? " (Override)" : ""));
                    setIcon((isOverridden(m) ? getEditorIcon(10, 3) : getEditorIcon(9, 3)));

                } else if (object instanceof Field f) {
                    if (f.getType() == Event.class) {
                        setText(f.getName());
                        setIcon(getEditorIcon(8, 2));
                    } else {
                        setText(f.getName());
                        setIcon(getEditorIcon(8, 3));
                    }
                } else if (object instanceof FieldReference fR) {
                	var s = fR.setting;
                	setText(s.getName());
                    setIcon(getEditorIcon(8, 3));
                }

                return this;
            }
            
            private boolean isOverridden(Method method) {
                Class<?> current = method.getDeclaringClass().getSuperclass();

                while (current != null && current != Object.class) {
                    try {
                        Method parent = current.getDeclaredMethod(
                            method.getName(),
                            method.getParameterTypes()
                        );

                        int modifiers = parent.getModifiers();

                        return !Modifier.isPrivate(modifiers)
                                && !Modifier.isStatic(modifiers)
                                && !Modifier.isStatic(method.getModifiers());

                    } catch (NoSuchMethodException ignored) {
                        current = current.getSuperclass();
                    }
                }

                return false;
            }
        });

        // Sağ alt: Dokümantasyon
        docPane = new JTextPane();
        docPane.setEditable(false);
        docPane.setContentType("text/html");

        // Sağ taraf: üst member listesi, alt doc
        JSplitPane rightSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
                new JScrollPane(memberList),
                new JScrollPane(docPane));
        rightSplit.setResizeWeight(0.4);

        // Ana split: sol class listesi, sağ panel
        JSplitPane mainSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
                new JScrollPane(classList),
                rightSplit);
        mainSplit.setResizeWeight(0.25);

        add(mainSplit, BorderLayout.CENTER);

        // Event'ler
        classList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) onClassSelected();
        });
        memberList.addTreeSelectionListener(_ -> onMemberSelected());

        // Class listesini doldur
        loadClasses();
    }

    public boolean isShowUnlisted() {
		return showUnlisted;
	}

	public void setShowUnlisted(boolean showUnlisted) {
		this.showUnlisted = showUnlisted;
		onClassSelected();
	}

	private void loadClasses() {
        List<Class<?>> classes = findNodeSubclasses();
        classList.setListData(classes.toArray(new Class[0]));
    }

    private List<Class<?>> findNodeSubclasses() {
        List<Class<?>> result = new ArrayList<>();
        result.addAll(InstanceList.getNodeClassList());
        result.add(Camera.class);
        result.add(Game.class);
        result.add(Workspace.class);
        result.add(PlayerService.class);
        result.add(Lighting.class);
        result.add(UIService.class);
        result.add(InputService.class);
        result.add(RunService.class);
        result.add(Debris.class);
        result.add(TweenService.class);
        
        // Enumlar ve Yardımcı Sınıflar
        result.addAll(LuaInit.initClasses().values());
        result.addAll(LuaInit.initEnums().values());
        
        return result;
    }

	@SuppressWarnings("unchecked")
	private void onClassSelected() {
        Class<?> clazz = classList.getSelectedValue();
        if (clazz == null) return;

        DefaultMutableTreeNode root =
                new DefaultMutableTreeNode("Objects");

        // Sınıf hiyerarşisini oluştur (seçilen sınıftan temel sınıfa)
        List<Class<?>> hierarchy = new ArrayList<>();

        Class<?> current = clazz;
        while (current != null && current != Object.class) {
            hierarchy.add(current);
            current = current.getSuperclass();
        }

        // Her sınıf için ayrı grup oluştur
        Map<Class<?>, DefaultMutableTreeNode> groups = new LinkedHashMap<>();

        for (Class<?> type : hierarchy) {
            DefaultMutableTreeNode group =
                    new DefaultMutableTreeNode(type);

            groups.put(type, group);
            root.add(group);
        }

        if (clazz.isEnum()) {
            DefaultMutableTreeNode group = groups.get(clazz);

            for (Object constant : clazz.getEnumConstants()) {
                group.add(new DefaultMutableTreeNode(constant));
            }
        } else {
            // Field'ları tanımlandıkları sınıfa yerleştir
            for (Field f : clazz.getFields()) {
                if (!f.isAnnotationPresent(LuaDoc.class)
                        && f.getType() != Event.class && !showUnlisted) {
                    continue;
                }

                DefaultMutableTreeNode group = groups.get(f.getDeclaringClass());

                if (group != null) {
                    group.add(new DefaultMutableTreeNode(f));
                }
            }
            
            // Settingleri ekle
            if (Node.class.isAssignableFrom(clazz)) {
            	try {
            		Node node = (Node) clazz.getConstructor().newInstance();
            		node.getNodeSettings().forEach(e -> {
            			var owner = e.getKey().getOwner();
            			
            			if (!Node.class.isAssignableFrom(owner))
            				return;
            			
            			e.getSettings().forEach(j -> {
            				var reference = new FieldReference((Class<? extends Node>)owner, e, j);
            				
            				DefaultMutableTreeNode group = groups.get(owner);

                            if (group != null) {
                                group.add(new DefaultMutableTreeNode(reference));
                            }
            			});
            		});;
            	} catch (Exception e) {
            		DikenEngine.errorLog("Node'un fieldleri generatelenirken bir hata oluştu: ", e);
            	}
            }

            // Methodları tanımlandıkları sınıfa yerleştir
            for (Method m : clazz.getMethods()) {
            	if (m.isAnnotationPresent(DontCoerce.class)) {
            		continue;
            	}
            	
                if (!m.isAnnotationPresent(LuaDoc.class) && !showUnlisted) {
                    continue;
                }

                DefaultMutableTreeNode group = groups.get(m.getDeclaringClass());

                if (group != null) {
                    group.add(new DefaultMutableTreeNode(m));
                }
            }
        }

        memberList.setModel(new javax.swing.tree.DefaultTreeModel(root));

        // Bütün sınıfları genişlet
        for (int i = 0; i < memberList.getRowCount(); i++) {
            memberList.expandRow(i);
        }

        docPane.setText("");
    }

    private void onMemberSelected() {
    	TreePath path = memberList.getSelectionPath();
        if (path == null) return;

        DefaultMutableTreeNode node =
                (DefaultMutableTreeNode) path.getLastPathComponent();

        Object selected = node.getUserObject();

        if (selected == null) return;
        
        if (selected instanceof Class<?>) {
            docPane.setText("");
            return;
        }

        if (selected instanceof Enum<?>) {
            memberList.clearSelection();
            return;
        }

        StringBuilder html = new StringBuilder("<html><body style='font-family:monospace; padding:8px'>");

        if (selected instanceof Method m) {
            LuaDoc doc = m.getAnnotation(LuaDoc.class);

            // İmza
            html.append("<b>").append(m.getReturnType().getSimpleName())
                .append(" ").append(m.getName()).append("(");
            Parameter[] params = m.getParameters();
            for (int i = 0; i < params.length; i++) {
                if (i > 0) html.append(", ");
                html.append(params[i].getType().getSimpleName())
                    .append(" ").append(params[i].getName());
            }
            
            html.append(") : [")
            .append(m.getReturnType().getSimpleName())
            .append("] (")
            .append(m.getDeclaringClass().getSimpleName())
            .append(") ");

            if (doc != null) {
                if (!doc.description().isEmpty())
                    html.append(doc.description()).append("<br><br>");
                if (doc.params().length > 0) {
                    html.append("<b>Parametreler:</b><br>");
                    for (String p : doc.params())
                        html.append("&nbsp;&nbsp;").append(p).append("<br>");
                    html.append("<br>");
                }
                if (!doc.returns().isEmpty())
                    html.append("<b>Döner:</b> ").append(doc.returns()).append("<br><br>");
                if (!doc.example().isEmpty())
                    html.append("<b>Örnek:</b><br><pre>").append(doc.example()).append("</pre>");
            }

        } else if (selected instanceof Field f) {
            LuaDoc doc = f.getAnnotation(LuaDoc.class);
            String kind = f.getType() == Event.class ? "Event" : "Field";

            html.append("<b>[").append(kind).append("] ")
                .append(f.getType().getSimpleName())
                .append(" ").append(f.getName())
                .append(" [")
                .append(f.getDeclaringClass().getSimpleName())
                .append("]")
                .append("</b><br><br>");

            if (doc != null && !doc.description().isEmpty()) {
                html.append(doc.description());
            }
        } else if (selected instanceof FieldReference fR) {
        	var s = fR.setting;
        	var defaultValue = s.getDefaultValue();
            var type = s.getType();
        	
            html.append("<b>[").append("Field").append("] ")
                .append(s.getName())
                .append(" [")
                .append(fR.ownerClass.getSimpleName())
                .append("]")
                .append("</b><br><br>");
            
            
            
            html.append("<b>Type:</b> " + type).append("<br>");
            html.append("<b>Type Class:</b> " + s.getTypeClass().getName()).append("<br>");
            if (type.equals(EnumSettingType.COLOR_PICKER)) {
            	int[] rgb = PixelToColor.toRGB((int) defaultValue);
            	var hexVersion = Integer.toUnsignedString((int) defaultValue, 16);
            	html.append("<b>Default Value:</b> [%d, %d, %d, %d] (%s)".formatted(
            			rgb[0],
            			rgb[1],
            			rgb[2],
            			rgb[3],
            			"0x" + hexVersion))
            	.append("<br>");
            } else {
            	html.append("<b>Default Value:</b> " + defaultValue).append("<br>");
            }
            html.append("<b>Is Changeable:</b> " + s.isChangeable()).append("<br>");
            html.append("<b>Is Default Value:</b> " + s.isDefault()).append("<br>");
            
            if (s.isSlider()) {
            	html.append("<b>Minimun Value:</b> " + s.getMin()).append("<br>");
            	html.append("<b>Maximun Value:</b> " + s.getMax()).append("<br>");
            } else if  (s.isListSelect()) {
            	html.append("<b>Options:</b>").append("<br>");
            	for (Object obj : s.getOptions()) {
            		html.append("&nbsp;&nbsp;" + obj).append("<br>");
            	}
            }
            
            html.append("<br>").append(s.getDescription());
        } else if (selected instanceof Enum<?> e) {
            LuaDoc doc = null;
            try {
                doc = e.getClass().getField(e.name()).getAnnotation(LuaDoc.class);
            } catch (NoSuchFieldException ex) { }

            html.append("<b>").append(e.name()).append("</b><br><br>");
            if (doc != null && !doc.description().isEmpty()) {
                html.append(doc.description());
            }
        }

        html.append("</body></html>");
        docPane.setText(html.toString());
    }
    
    private static ImageIcon getEditorIcon(int x, int y) {
		if (x >= 0 && y >= 0) {
			// load icon
			ImageIcon imageIcon;
			try {
				var image = ((ArrayBitmap) ResourceLocator.getResource("editor_icons")).getBitmap(x, y);
				imageIcon = new ImageIcon(image.toImage());
			} catch (Exception ignore) {
				imageIcon = new ImageIcon(IOResource.missingTexture.toImage());
			} 
			
			return imageIcon;
		}
		
		return null;
	}
    
	private static Icon getNodeIcon(Class<? extends Node> clazz) {
		Node node = null;
        try {
			node = (Node) clazz.getDeclaredConstructor().newInstance();
		} catch (Exception e) {
			node = InstanceList.getRegisteredNode(clazz);
		}
        
        if (node == null) {
			return (getEditorIcon(12, 3));
		} else {
			return (new ImageIcon(node.getNodeSettings().getLast().getKey().getImage().toImage()));
		}
	}
	
	private class FieldReference {
		public Class<? extends Node> ownerClass;
		@SuppressWarnings("unused")
		public SettingCategory ownerCategory;
		
		public Setting<?> setting;

		public FieldReference(Class<? extends Node> ownerClass, SettingCategory ownerCategory, Setting<?> setting) {
			super();
			this.ownerClass = ownerClass;
			this.ownerCategory = ownerCategory;
			this.setting = setting;
		}
	}
}