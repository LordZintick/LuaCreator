package com.github.lordzintick.util;

import net.mcreator.element.GeneratableElement;
import org.luaj.vm2.Lua;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.Varargs;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Optional;

public interface ElementConfigurator<E extends GeneratableElement> {
    void configure(LuaTable config, ConfiguratorContext ctx);

    record ConfiguratorContext<E extends GeneratableElement>(E element) {
        public void setField(String name, Object value) {
            Optional<Field> field = Arrays.stream(element.getClass().getFields())
                    .filter(f -> f.getName().equals(name))
                    .findFirst();

            field.ifPresent(f -> {
                try {
                    f.set(element, value);
                } catch (IllegalAccessException e) {
                    throw new RuntimeException(e);
                }
            });
        }

        public void setString(String name, LuaValue value) {
            setField(name, value.tojstring());
        }

        public void setInt(String name, LuaValue value) {
            setField(name, value.toint());
        }

        public void setFloat(String name, LuaValue value) {
            setField(name, value.tofloat());
        }

        public void setDouble(String name, LuaValue value) {
            setField(name, value.todouble());
        }

        public void setBoolean(String name, LuaValue value) {
            setField(name, value.toboolean());
        }

        public void setPrimitive(String name, LuaValue value) {
            switch (value.typename()) {
                case "string" -> setString(name, value);
                case "number" -> {
                    if (value.isint()) {
                        setInt(name, value);
                    } else {
                        setDouble(name, value);
                    }
                }
                case "boolean" -> setBoolean(name, value);
            }
        }

        public void setPrimitivesFromTable(LuaTable table) {
            if (table.isnil() || !table.istable()) return;

            LuaUtil.forEach(table, (k, v) -> setPrimitive(k.tojstring(), v));
        }
    }
}
