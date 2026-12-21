-- @templatename Example: Element Creation

function run()
    local elemName = mcreator:addElement( -- This adds a new element to the workspace. This returns the name of the element if successful.
        "item", -- This is the type name of the element, such as "item," "block," "livingentity," etc.
                -- These are exactly as defined in the ModElementTypeLoader, so they don't have any underscores.
        "RedIngot", -- This is the name of the new element, exactly as you would type it in the "new element" dialog.
        { -- This table is how you configure the mod element; this uses reflection to dynamically set object fields, so you may want to inspect the source code first.
            override = true, -- This is the only manually-set value. If this is true, an element with the same name will be deleted and this one will override it.
                             -- If this is false, it will cause an error if a mod element with the same name already exists.

            name = "Red Ingot",
            texture = "red_ingot", -- All types that extend MappableElement just need a string ID for the element.
            creativeTabs = { -- Lists can be defined, too.
                "MATERIALS" -- This is the "Ingredients" tab. All tab names are all caps, but custom tabs are like this: CUSTOM:MyCustomTab
            }
        }
    )
    mcreator:showMessage("Added new element '" .. elemName .. "'", "info", "Mod Element Creation Complete") -- This shows a dialog box
end