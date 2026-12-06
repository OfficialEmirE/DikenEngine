package me.ramazanenescik04.diken.scripting.coerce;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import org.luaj.vm2.LuaError;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaUserdata;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.Varargs;
import org.luaj.vm2.lib.VarArgFunction;
import org.luaj.vm2.lib.jse.CoerceJavaToLua;
import org.luaj.vm2.lib.jse.CoerceLuaToJava;

import me.ramazanenescik04.diken.game.Node;
import me.ramazanenescik04.diken.game.setting.Setting;

/** Converts Java values to Lua values without exposing opted-out methods. */
public final class LuaCoerce {
	private static final LuaTable ENUM_METATABLE = createEnumMetatable();

	private LuaCoerce() {}

	private static LuaTable createEnumMetatable() {
		LuaTable metatable = new LuaTable();
		metatable.rawset("__dikenEnum", LuaValue.TRUE);
		metatable.rawset("__eq", new VarArgFunction() {
			@Override
			public Varargs onInvoke(Varargs args) {
				Object first = args.arg1().touserdata();
				Object second = args.arg(2).touserdata();
				return LuaValue.valueOf(first.equals(second));
			}
		});
		return metatable;
	}

	public static LuaValue coerce(Object value) {
		return coerce(value, new IdentityHashMap<>());
	}

	private static LuaValue coerce(Object value, Map<Object, LuaValue> seen) {
		if (value == null) return LuaValue.NIL;
		if (value instanceof LuaValue luaValue) return luaValue;

		if (value instanceof Enum<?> enumValue) return new EnumUserdata(enumValue);
		if (value instanceof Class<?> clazz && clazz.isEnum()) return enumClassTable(clazz);

		LuaValue known = seen.get(value);
		if (known != null) return known;

		if (value instanceof Map<?, ?> map) {
			var table = new MapLuaTable(map, seen);
			seen.put(value, table);
			table.initialize();
			return table;
		}
		if (value instanceof Collection<?> collection) {
			var table = new LuaTable();
			seen.put(value, table);
			int index = 1;
			for (Object element : collection) table.rawset(index++, coerce(element, seen));
			return table;
		}
		if (value.getClass().isArray()) {
			var table = new LuaTable();
			seen.put(value, table);
			for (int i = 0; i < Array.getLength(value); i++) table.rawset(i + 1, coerce(Array.get(value, i), seen));
			return table;
		}
		if (isLuaScalar(value) || value instanceof Class<?>) return CoerceJavaToLua.coerce(value);

		var userdata = new CoercedObject(value);
		seen.put(value, userdata);
		return userdata;
	}

	private static boolean isLuaScalar(Object value) {
		return value instanceof String || value instanceof Boolean || value instanceof Number || value instanceof Character;
	}

	private static LuaTable enumClassTable(Class<?> enumClass) {
		LuaTable table = new LuaTable();
		for (Object constant : enumClass.getEnumConstants()) {
			Enum<?> enumValue = (Enum<?>) constant;
			table.rawset(enumValue.name(), new EnumUserdata(enumValue));
		}
		table.rawset("values", new VarArgFunction() {
			@Override
			public Varargs onInvoke(Varargs args) {
				Object[] values = enumClass.getEnumConstants();
				LuaTable result = new LuaTable();
				for (int i = 0; i < values.length; i++) result.rawset(i + 1, new EnumUserdata((Enum<?>) values[i]));
				return result;
			}
		});
		return table;
	}

	private static Object toJava(LuaValue value, Class<?> targetType) {
		if (value == null || value.isnil()) {
			if (targetType.isPrimitive()) throw new LuaError("nil cannot be converted to " + targetType.getSimpleName());
			return null;
		}
		if (LuaValue.class.isAssignableFrom(targetType)) {
			if (targetType.isInstance(value)) return value;
			throw new LuaError("Lua value is not a " + targetType.getSimpleName());
		}

		if (value instanceof LuaUserdata userdata) {
			Object raw = userdata.touserdata();
			if (targetType.isInstance(raw) || targetType == Object.class) return raw;
		}
		if (targetType.isEnum()) {
			String name = value.isstring() ? value.checkjstring() : value.tojstring();
			@SuppressWarnings({ "unchecked", "rawtypes" })
			Object enumValue = Enum.valueOf((Class<? extends Enum>) targetType.asSubclass(Enum.class), name);
			return enumValue;
		}
		if (value.istable() && Map.class.isAssignableFrom(targetType)) return tableToMap(value.checktable(), targetType);
		if (value.istable() && Collection.class.isAssignableFrom(targetType)) return tableToCollection(value.checktable(), targetType);
		if (value.istable() && targetType.isArray()) {
			LuaTable table = value.checktable();
			int length = table.length();
			Object array = Array.newInstance(targetType.getComponentType(), length);
			for (int i = 1; i <= length; i++) Array.set(array, i - 1, toJava(table.get(i), targetType.getComponentType()));
			return array;
		}
		if (targetType == Object.class) {
			if (value.isboolean()) return value.toboolean();
			if (value.isnumber()) return value.isint() ? value.toint() : value.todouble();
			if (value.isstring()) return value.tojstring();
			if (value.istable()) return tableToMap(value.checktable(), Map.class);
		}
		try {
			return CoerceLuaToJava.coerce(value, targetType);
		} catch (RuntimeException e) {
			throw new LuaError("Cannot convert Lua " + value.typename() + " to " + targetType.getSimpleName());
		}
	}

	private static Map<Object, Object> tableToMap(LuaTable table, Class<?> targetType) {
		Map<Object, Object> result = createMap(targetType);
		LuaValue key = LuaValue.NIL;
		while (true) {
			Varargs entry = table.next(key);
			key = entry.arg1();
			if (key.isnil()) break;
			Object javaKey = toJava(key, Object.class);
			if (javaKey != null) result.put(javaKey, toJava(entry.arg(2), Object.class));
		}
		return result;
	}

	private static Collection<Object> tableToCollection(LuaTable table, Class<?> targetType) {
		Collection<Object> result = createCollection(targetType);
		for (int i = 1; i <= table.length(); i++) result.add(toJava(table.get(i), Object.class));
		return result;
	}

	@SuppressWarnings("unchecked")
	private static Map<Object, Object> createMap(Class<?> targetType) {
		if (!targetType.isInterface() && !Modifier.isAbstract(targetType.getModifiers())) {
			try {
				return (Map<Object, Object>) targetType.getDeclaredConstructor().newInstance();
			} catch (ReflectiveOperationException | ClassCastException ignored) {
				// Fall back to the common Map implementation.
			}
		}
		return new LinkedHashMap<>();
	}

	@SuppressWarnings("unchecked")
	private static Collection<Object> createCollection(Class<?> targetType) {
		if (!targetType.isInterface() && !Modifier.isAbstract(targetType.getModifiers())) {
			try {
				return (Collection<Object>) targetType.getDeclaredConstructor().newInstance();
			} catch (ReflectiveOperationException | ClassCastException ignored) {
				// Fall back to the common Collection implementation.
			}
		}
		if (java.util.Set.class.isAssignableFrom(targetType)) return new java.util.LinkedHashSet<>();
		return new java.util.ArrayList<>();
	}

	private static final class CoercedObject extends LuaUserdata {
		private final Object target;

		CoercedObject(Object target) {
			super(target);
			this.target = target;
		}

		@Override
		public String tojstring() {
			return target.toString();
		}

		@Override
		public LuaValue get(LuaValue key) {
			if (!key.isstring()) return LuaValue.NIL;
			String name = key.tojstring();
			if (name.equals("Properties") || name.equals("properties")) return new PropertyTable(target);
			if (name.equals("getNodeSettings") || name.equals("getPropertyList0")) return LuaValue.NIL;
			java.util.List<Method> methods = publicMethods(target.getClass(), name);
			if (!methods.isEmpty()) return new BoundMethod(target, methods);
			Setting<?> property = findProperties(target).get(name);
			if (property != null) return coerce(property.getValue());
			Field field = publicField(target.getClass(), name);
			if (field != null) {
				try {
					return coerce(field.get(target));
				} catch (IllegalAccessException e) {
					throw new LuaError("Could not read field " + name);
				}
			}
			if (target instanceof Node node) {
				Node child = node.findFirstChild(name);
				if (child != null) return coerce(child);
			}
			return LuaValue.NIL;
		}

		@Override
		public void set(LuaValue key, LuaValue value) {
			if (!key.isstring()) throw new LuaError("Object keys must be strings");
			String name = key.tojstring();
			Setting<?> setting = findProperties(target).get(name);
			if (setting != null) {
				setProperty(target, setting, value);
				return;
			}
			Field field = publicField(target.getClass(), name);
			if (field == null || Modifier.isFinal(field.getModifiers()))
				throw new LuaError("Unknown or read-only property: " + name);
			try {
				field.set(target, toJava(value, field.getType()));
			} catch (IllegalAccessException e) {
				throw new LuaError("Could not write field " + name);
			}
		}
	}

	private static Field publicField(Class<?> type, String name) {
		try {
			Field field = type.getField(name);
			return Modifier.isStatic(field.getModifiers()) ? null : field;
		} catch (NoSuchFieldException ignored) {
			return null;
		}
	}

	private static final class PropertyTable extends LuaTable {
		private final Object target;

		PropertyTable(Object target) {
			this.target = target;
			findProperties(target).forEach((name, setting) -> rawset(name, coerce(setting.getValue())));
		}

		@Override
		public LuaValue get(LuaValue key) {
			if (key.isstring()) {
				Setting<?> setting = findProperties(target).get(key.tojstring());
				if (setting != null) return coerce(setting.getValue());
			}
			return super.get(key);
		}

		@Override
		public void set(LuaValue key, LuaValue value) {
			if (!key.isstring()) throw new LuaError("Property names must be strings");
			Setting<?> setting = findProperties(target).get(key.tojstring());
			if (setting == null) throw new LuaError("Unknown or read-only property: " + key.tojstring());
			setProperty(target, setting, value);
			rawset(key, coerce(setting.getValue()));
		}
	}

	@SuppressWarnings({ "rawtypes", "unchecked" })
	private static void setProperty(Object target, Setting setting, LuaValue value) {
		if (!setting.isChangeable()) throw new LuaError("Property is read-only: " + setting.getName());
		Object converted = toJava(value, setting.getTypeClass());
		if (converted == null) throw new LuaError("nil cannot be assigned to property: " + setting.getName());
		if (target instanceof Node node) {
			node.setProperty(setting.getName(), converted);
			return;
		}

		setting.setValue(converted);
	}

	private static Map<String, Setting<?>> findProperties(Object target) {
		if (!(target instanceof Node node)) return Map.of();
		//node.invalidateSettings();
		return node.getPropertyMap0();
	}

	private static java.util.List<Method> publicMethods(Class<?> type, String name) {
		java.util.List<Method> result = new java.util.ArrayList<>();
		for (Method method : type.getMethods()) {
			if (!method.getName().equals(name) || method.getDeclaringClass() == Object.class
					|| isDontCoerce(method) || method.isBridge() || method.isSynthetic()
					|| Modifier.isStatic(method.getModifiers())
					|| method.getName().equals("getNodeSettings") || method.getName().equals("getPropertyList0")) continue;
			result.add(method);
		}
		return result;
	}

	private static boolean isDontCoerce(Method method) {
		if (method.isAnnotationPresent(DontCoerce.class)) return true;
		for (Class<?> current = method.getDeclaringClass().getSuperclass(); current != null; current = current.getSuperclass()) {
			try {
				if (current.getDeclaredMethod(method.getName(), method.getParameterTypes()).isAnnotationPresent(DontCoerce.class)) return true;
			} catch (NoSuchMethodException ignored) {
				// Continue checking higher base classes.
			}
		}
		return hasDontCoerceInterface(method.getDeclaringClass(), method);
	}

	private static boolean hasDontCoerceInterface(Class<?> type, Method method) {
		for (Class<?> iface : type.getInterfaces()) {
			try {
				if (iface.getMethod(method.getName(), method.getParameterTypes()).isAnnotationPresent(DontCoerce.class)) return true;
			} catch (NoSuchMethodException ignored) {
				// This interface does not declare the method.
			}
			if (hasDontCoerceInterface(iface, method)) return true;
		}
		Class<?> parent = type.getSuperclass();
		return parent != null && hasDontCoerceInterface(parent, method);
	}

	private static final class BoundMethod extends VarArgFunction {
		private final Object target;
		private final java.util.List<Method> methods;

		BoundMethod(Object target, java.util.List<Method> methods) {
			this.target = target;
			this.methods = methods;
		}

		@Override
		public Varargs onInvoke(Varargs args) {
			int first = args.narg() > 0 && args.arg1() instanceof CoercedObject self && self.target == target ? 2 : 1;
			Method selected = null;
			Object[] selectedArgs = null;
			int selectedCost = Integer.MAX_VALUE;

			for (Method method : methods) {
				Object[] converted = convertArguments(method, args, first);
				if (converted == null) continue;
				int cost = conversionCost(method, args, first);
				if (cost < selectedCost) {
					selected = method;
					selectedArgs = converted;
					selectedCost = cost;
				}
			}
			if (selected == null) throw new LuaError("No matching overload for " + target.getClass().getSimpleName() + "." + methods.getFirst().getName());
			try {
				return coerce(selected.invoke(target, selectedArgs));
			} catch (InvocationTargetException e) {
				Throwable cause = e.getCause() == null ? e : e.getCause();
				throw new LuaError(cause.getMessage() == null ? cause.toString() : cause.getMessage());
			} catch (ReflectiveOperationException | IllegalArgumentException e) {
				throw new LuaError("Could not call " + selected.getName() + ": " + e.getMessage());
			}
		}

		private Object[] convertArguments(Method method, Varargs args, int first) {
			Class<?>[] types = method.getParameterTypes();
			int count = args.narg() - first + 1;
			if ((!method.isVarArgs() && count != types.length) || (method.isVarArgs() && count < types.length - 1)) return null;
			Object[] converted = new Object[types.length];
			try {
				for (int i = 0; i < types.length; i++) {
					if (method.isVarArgs() && i == types.length - 1) {
						Class<?> componentType = types[i].getComponentType();
						int varCount = count - i;
						Object array = Array.newInstance(componentType, varCount);
						for (int j = 0; j < varCount; j++) Array.set(array, j, toJava(args.arg(first + i + j), componentType));
						converted[i] = array;
					} else {
						converted[i] = toJava(args.arg(first + i), types[i]);
					}
				}
				return converted;
			} catch (RuntimeException e) {
				return null;
			}
		}

		private int conversionCost(Method method, Varargs args, int first) {
			Class<?>[] types = method.getParameterTypes();
			int cost = 0;
			for (int i = 0; i < args.narg() - first + 1; i++) {
				int parameter = Math.min(i, types.length - 1);
				Class<?> type = types[parameter];
				if (method.isVarArgs() && parameter == types.length - 1) type = type.getComponentType();
				LuaValue value = args.arg(first + i);
				if (value instanceof LuaUserdata userdata && type.isInstance(userdata.touserdata())) continue;
				if (LuaValue.class.isAssignableFrom(type) && type.isInstance(value)) continue;
				if (type == Object.class) { cost += 8; continue; }
				if (value.isstring() && type == String.class) continue;
				if (value.isboolean() && (type == boolean.class || type == Boolean.class)) continue;
				if (value.isnumber()) {
					if ((type == int.class || type == Integer.class) && value.isint()) continue;
					if (type == long.class || type == Long.class) { cost += 1; continue; }
					if (type == double.class || type == Double.class || type == Number.class) { cost += 2; continue; }
					if (type == float.class || type == Float.class) { cost += 3; continue; }
				}
				if (value.istable() && Map.class.isAssignableFrom(type)) continue;
				if (value.istable() && Collection.class.isAssignableFrom(type)) { cost += 1; continue; }
				if (type.isEnum() && (value.isstring() || value.isuserdata())) { cost += 1; continue; }
				cost += 5;
			}
			return cost;
		}
	}

	private static final class EnumUserdata extends LuaUserdata {
		private final Enum<?> value;

		EnumUserdata(Enum<?> value) {
			super(value, ENUM_METATABLE);
			this.value = value;
		}

		@Override
		public String tojstring() {
			return value.name();
		}

		@Override
		public LuaValue get(LuaValue key) {
			if (key.isstring()) {
				return switch (key.tojstring()) {
					case "name" -> LuaValue.valueOf(value.name());
					case "ordinal" -> LuaValue.valueOf(value.ordinal());
					default -> LuaValue.NIL;
				};
			}
			return LuaValue.NIL;
		}
	}

	private static final class MapLuaTable extends LuaTable {
		private final Map<?, ?> source;
		private final Map<Object, LuaValue> seen;

		MapLuaTable(Map<?, ?> source, Map<Object, LuaValue> seen) {
			this.source = source;
			this.seen = seen;
		}

		void initialize() {
			source.forEach((key, value) -> {
				LuaValue luaKey = coerce(key, seen);
				if (!luaKey.isnil()) super.rawset(luaKey, coerce(value, seen));
			});
		}

		@Override
		public void set(LuaValue key, LuaValue value) {
			Object javaKey = toJava(key, Object.class);
			try {
				@SuppressWarnings("unchecked")
				Map<Object, Object> writable = (Map<Object, Object>) source;
				if (value.isnil()) writable.remove(javaKey);
				else writable.put(javaKey, value.isuserdata() ? value.touserdata() : value.istable() ? tableToMap(value.checktable(), Map.class) : toJava(value, Object.class));
			} catch (UnsupportedOperationException e) {
				throw new LuaError("Map is read-only");
			}
			super.set(key, value);
		}
	}
}
