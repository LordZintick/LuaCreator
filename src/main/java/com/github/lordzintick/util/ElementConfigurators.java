package com.github.lordzintick.util;

import net.mcreator.element.GeneratableElement;
import net.mcreator.element.ModElementType;
import net.mcreator.element.types.Item;

import java.util.HashMap;

public final class ElementConfigurators {
    private ElementConfigurators() {}

    public static final HashMap<ModElementType<?>, ElementConfigurator<?>> configurators = new HashMap<>();


    public static final ElementConfigurator<Item> ITEM = register((ModElementType<Item>) ModElementType.ITEM, (config, ctx) -> {
        ctx.setPrimitivesFromTable(config);

        ctx.setField("creativeTabs", );
    });


    private static <E extends GeneratableElement> ElementConfigurator<E> register(ModElementType<E> type, ElementConfigurator<E> configurator) {
        configurators.put(type, configurator);
        return configurator;
    }
}
