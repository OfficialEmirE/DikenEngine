package me.ramazanenescik04.diken.scripting;

import java.awt.Point;
import java.awt.event.*;
import java.util.*;

import org.luaj.vm2.Globals;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.Varargs;
import org.luaj.vm2.lib.VarArgFunction;

import me.ramazanenescik04.diken.game.Instance;
import me.ramazanenescik04.diken.game.Node;
import me.ramazanenescik04.diken.game.NodeResource;
import me.ramazanenescik04.diken.game.event.Event;
import me.ramazanenescik04.diken.game.event.Signal;
import me.ramazanenescik04.diken.game.nodes.Camera;
import me.ramazanenescik04.diken.game.nodes.ImageType;
import me.ramazanenescik04.diken.game.nodes.Light;
import me.ramazanenescik04.diken.game.nodes.Part;
import me.ramazanenescik04.diken.game.services.Tween;
import me.ramazanenescik04.diken.game.services.TweenInfo;
import me.ramazanenescik04.diken.gui.UDim2;
import me.ramazanenescik04.diken.gui.component.Panel;
import me.ramazanenescik04.diken.gui.component.Text;
import me.ramazanenescik04.diken.input.InputHandler;
import me.ramazanenescik04.diken.resource.EnumResource;

import me.ramazanenescik04.diken.scripting.coerce.LuaCoerce;

public class LuaInit {
	
	public static Map<String, Class<?>> initClasses() {
		Map<String, Class<?>> enumList = new HashMap<>();
		enumList.put("UDim2", UDim2.class);
		enumList.put("KeyEvent", KeyEvent.class);
		enumList.put("MouseEvent", MouseEvent.class);
		enumList.put("NodeResource", NodeResource.class);
		enumList.put("InputHandeler", InputHandler.class);
		enumList.put("Point", Point.class);
		enumList.put("Event", Event.class);
		enumList.put("Signal", Signal.class);
		enumList.put("TweenInfo", TweenInfo.class);
		enumList.put("Tween", Tween.class);
		
		return enumList;
	}
	
	public static Map<String, Class<? extends Enum<?>>> initEnums() {
		var spriteEnum = (ImageType.class);
		var cameraEnum = (Camera.CameraType.class);
		var panelEnum = (Panel.BorderStyle.class);
		var resourceEnum = (EnumResource.class);
		var lightEnum = (Light.LightType.class);
		var partEnum = (Part.Surface.class);
		
		Map<String, Class<? extends Enum<?>>> enumList = new HashMap<>();
		enumList.put("CameraType", cameraEnum);
		enumList.put("LightType", lightEnum);
		enumList.put("Surface", partEnum);
		enumList.put("BorderStyle", panelEnum);
		enumList.put("ImageType", spriteEnum);
		enumList.put("ResourceType", resourceEnum);
		enumList.put("TextPosition", Text.TextPosition.class);
		enumList.put("RenderType", Instance.RenderType.class);
		enumList.put("EUOptions", Node.EIOptions.class);
		enumList.put("EasingStyle", TweenInfo.EasingStyle.class);
		enumList.put("EasingDirection", TweenInfo.EasingDirection.class);
		enumList.put("PlaybackState", Tween.PlaybackState.class);
		
		return enumList;
	}
	
	public static void initClasses(Globals globals) {
		initClasses().entrySet().forEach(e -> {
			globals.set(e.getKey(), LuaCoerce.coerce(e.getValue()));
		});
		LuaTable udim2 = new LuaTable();
		udim2.set("zero", LuaCoerce.coerce(UDim2.zero));
		VarArgFunction createUDim2 = new VarArgFunction() {
			@Override
			public Varargs onInvoke(Varargs args) {
				return LuaCoerce.coerce(new UDim2(args.arg(1).checkdouble(), args.arg(2).checkint(),
						args.arg(3).checkdouble(), args.arg(4).checkint()));
			}
		};
		udim2.set("new", createUDim2);
		udim2.set("of", createUDim2);
		globals.set("UDim2", udim2);

		LuaTable tweenInfo = new LuaTable();
		tweenInfo.set("new", new VarArgFunction() {
			@Override
				public Varargs onInvoke(Varargs args) {
					double duration = args.arg(1).checkdouble();
					TweenInfo.EasingStyle style = enumValue(args.arg(2), TweenInfo.EasingStyle.class,
							TweenInfo.EasingStyle.Quad);
					TweenInfo.EasingDirection direction = enumValue(args.arg(3), TweenInfo.EasingDirection.class,
							TweenInfo.EasingDirection.Out);
					int repeatCount = args.arg(4).isnil() ? 0 : args.arg(4).checkint();
					boolean reverses = !args.arg(5).isnil() && args.arg(5).toboolean();
					double delay = args.arg(6).isnil() ? 0.0 : args.arg(6).checkdouble();
					return LuaCoerce.coerce(new TweenInfo(duration, style, direction, repeatCount, reverses, delay));
				}
			});
		globals.set("TweenInfo", tweenInfo);
	}

	private static <T extends Enum<T>> T enumValue(LuaValue value, Class<T> type, T defaultValue) {
		if (value.isnil()) return defaultValue;
		Object raw = value.isuserdata() ? value.touserdata() : null;
		if (type.isInstance(raw)) return type.cast(raw);
		return Enum.valueOf(type, value.tojstring());
	}

	public static void initEnums(Globals globals) {
		LuaTable enumTable = new LuaTable();
		
		initEnums().entrySet().forEach(e -> {
			enumTable.set(e.getKey(), LuaCoerce.coerce(e.getValue()));
		});
		
		globals.set("Enum", enumTable);
	}
}
