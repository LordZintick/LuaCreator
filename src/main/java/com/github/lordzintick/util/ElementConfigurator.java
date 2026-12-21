package com.github.lordzintick.util;

import com.github.lordzintick.lua.MCreatorLuaAPI;
import net.mcreator.element.parts.*;
import net.mcreator.element.parts.procedure.*;
import net.mcreator.generator.mapping.MappableElement;
import net.mcreator.ui.MCreator;
import net.mcreator.workspace.Workspace;
import net.mcreator.workspace.elements.ModElement;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;
import org.reflections.Reflections;

import javax.swing.text.html.Option;
import java.lang.reflect.*;
import java.util.*;
import java.util.function.BiFunction;
import java.util.function.Function;

public final class ElementConfigurator {
    private static final Logger LOG = LogManager.getLogger(ElementConfigurator.class);

    private ElementConfigurator() {}

    private static final Map<String, BiFunction<MCreator, LuaValue, ?>> FACTORIES = new HashMap<>();

    static {
        Reflections elementParts = new Reflections("net.mcreator.element.parts");
        Set<Class<? extends MappableElement>> mappableElems = elementParts.getSubTypesOf(MappableElement.class);
        mappableElems.forEach(elem -> {
            if (elem.isInterface() || Modifier.isAbstract(elem.getModifiers())) return;

            try {
                Constructor<? extends MappableElement> constructor = elem.getDeclaredConstructor(Workspace.class, String.class);
                FACTORIES.put(elem.getTypeName(), factory((m, v) -> {
                    try {
                        return constructor.newInstance(m, v);
                    } catch (ReflectiveOperationException e) {
                        throw new RuntimeException("An error occurred when loading element factories:", e);
                    }
                }));
            } catch (NoSuchMethodException _) {}
        });

        FACTORIES.put(TextureHolder.class.getTypeName(), factory(TextureHolder::new));

        FACTORIES.put(Procedure.class.getTypeName(), singleFactory(Procedure::new));
        FACTORIES.put(LogicProcedure.class.getTypeName(), singleFactory(s -> new LogicProcedure(s, true)));
        FACTORIES.put(StringProcedure.class.getTypeName(), singleFactory(s -> new StringProcedure(s, "")));
        FACTORIES.put(NumberProcedure.class.getTypeName(), singleFactory(s -> new NumberProcedure(s, 0)));
        FACTORIES.put(StringListProcedure.class.getTypeName(), singleFactory(s -> new StringListProcedure(s, List.of())));
    }

    private static <T> BiFunction<MCreator, LuaValue, T> factory(BiFunction<Workspace, String, T> constructor) {
        return (m, v) -> {
            if (v.isnil()) return null;
            if (v.isuserdata()) {
                LOG.warn("V is Userdata!! V: {}", v.tojstring());
                //return null;
            }
            return constructor.apply(m.getWorkspace(), v.tojstring());
        };
    }

    private static <T> BiFunction<MCreator, LuaValue, T> singleFactory(Function<String, T> constructor) {
        return (_, v) -> constructor.apply(v.checkjstring());
    }

    private static <T> BiFunction<MCreator, LuaValue, T> elementRef(Class<T> expectedType) {
        return (m, v) -> {
            ModElement elem = m.getWorkspace().getModElementByName(v.checkjstring());

            if (elem == null) throw new IllegalArgumentException("Could not find " + expectedType.getSimpleName() + " \"" + v.tojstring() + "\"");
            if (!expectedType.isInstance(elem)) throw new IllegalArgumentException("Bad element type: expected \"" + expectedType.getSimpleName() + "\", got \"" + elem.getClass().getSimpleName() + "\"");

            return (T) elem;
        };
    }

    private static Optional<Field> getField(Object obj, String name) {
        return Arrays.stream(obj.getClass().getFields())
                .filter(f -> f.getName().equals(name))
                .findFirst();
    }

    public static void setField(Object obj, String name, Object value) {
        getField(obj, name).ifPresent(f -> {
            try {
                f.set(obj, value);
            } catch (IllegalAccessException e) {
                throw new RuntimeException(e);
            }
        });
    }

    public static void setArray(Object obj, String name, LuaTable table, Function<LuaValue, Object> mapper) {
        Optional<Field> fieldOpt = getField(obj, name);
        if (fieldOpt.isEmpty()) return;
        Field field = fieldOpt.get();

        Class<?> fieldType = field.getType();
        if (!fieldType.isArray()) throw new IllegalArgumentException("Field \"" + name + "\" is not an array.");

        Class<?> componentType = fieldType.getComponentType();
        int length = table.rawlen();
        Object typedArray = Array.newInstance(componentType, length);

        for (int i = 1; i <= length; i++) {
            LuaValue luaItem = table.get(i);
            if (luaItem.isnil()) {
                Array.set(typedArray, i - 1, LuaValue.NIL);
                continue;
            }
            Object mappedValue = mapper.apply(luaItem);

            Array.set(typedArray, i - 1, mappedValue);
        }

        setField(obj, name, typedArray);
    }

    public static void setString(Object obj, String name, LuaValue value) {
        setField(obj, name, value.tojstring());
    }

    public static void setInt(Object obj, String name, LuaValue value) {
        setField(obj, name, value.toint());
    }

    public static void setFloat(Object obj, String name, LuaValue value) {
        setField(obj, name, value.tofloat());
    }

    public static void setDouble(Object obj, String name, LuaValue value) {
        setField(obj, name, value.todouble());
    }

    public static void setBoolean(Object obj, String name, LuaValue value) {
        setField(obj, name, value.toboolean());
    }

    public static void setPrimitive(Object obj, String name, LuaValue value) {
        switch (value.typename()) {
            case "string" -> setString(obj, name, value);
            case "number" -> {
                if (value.isint()) {
                    setInt(obj, name, value);
                } else {
                    setDouble(obj, name, value);
                }
            }
            case "boolean" -> setBoolean(obj, name, value);
        }
    }

    public static void setFromTable(Object obj, LuaTable table, MCreator mcreator) {
        if (!table.istable()) return;

        LuaUtil.forEach(table, (k, v) -> {
            String name = k.checkjstring().trim();
            if (LuaUtil.BLOCKED_FIELDS.contains(name)) return;

            Optional<Field> field = getField(obj, name);
            if (field.isEmpty()) throw new IllegalArgumentException("\"" + name + "\" does not exist on \"" + obj.getClass().getSimpleName() + "\"");
            Class<?> fieldType = field.get().getType();

            var factory = FACTORIES.get(fieldType.getTypeName());

            if (fieldType.isPrimitive() || (String.class.isAssignableFrom(fieldType) && v.isstring())) {
                setPrimitive(obj, name, v);
            } else {
                if (fieldType.isArray() && v.istable()) {
                    Class<?> elemType = fieldType.getComponentType();

                    var elemFactory = FACTORIES.get(elemType.getTypeName());

                    if (elemFactory == null) {
                        LOG.warn("No element factory found for \"{}\"; tried \"{}\"", elemType.getSimpleName(), elemType.getTypeName());
                        return;
                    }

                    setArray(obj, name, v.checktable(), elem -> {
                        if (elem.isnil()) return null;
                        return elemFactory.apply(mcreator, elem);
                    });
                } else if (List.class.isAssignableFrom(fieldType) && v.istable()) {
                    Type type = field.get().getGenericType();

                    if (type instanceof ParameterizedType parameterizedType) {
                        Type elementType = parameterizedType.getActualTypeArguments()[0];
                        String typeName = elementType.getTypeName();

                        var elemFactory = FACTORIES.get(typeName);

                        if (elemFactory == null) {
                            LOG.warn("No element factory found for \"{}\"; tried \"{}\"", fieldType.getSimpleName(), typeName);
                            return;
                        }

                        setList(obj, mcreator, name, v, elemFactory);
                    }
                } else {
                    if (factory == null) {
                        LOG.warn("No factory found for \"{}\"", fieldType.getSimpleName());
                        return;
                    }

                    setField(obj, name, factory.apply(mcreator, v));
                }
            }
        });
    }

    public static <T> void setList(Object obj, MCreator mcreator, String name, LuaValue value, BiFunction<MCreator, LuaValue, T> factory) {
        if (!value.istable()) return;

        List<T> elements = new ArrayList<>();
        LuaUtil.forEach(value.checktable(), (_, v) -> elements.add(factory.apply(mcreator, v)));

        setField(obj, name, elements);
    }
}
