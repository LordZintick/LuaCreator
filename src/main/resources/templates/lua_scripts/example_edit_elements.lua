-- @templatename Example: Edit Elements

function run()
    local changed = mcreator:editMatching( -- This finds all mod elements that meet a certain predicate and edits their values. This returns a list of changed mod elements.
        function (info)
            -- This is the predicate function. If this returns true, an element will be edited. If false, the element will be skipped.
            -- The info object holds a table of all of the element's fields, which depend on what type of element it is.
            -- It also holds "_elementName" and "_elementType" entries for the element's name and type, respectively.
            return true
        end,
        function (info)
            -- This function is the patcher function. It should returns a table of values with idential format to the one used in mcreator:addElement(), albeit without the "override" field.
            -- The info object holds the same values as the predicate info object.
            -- Example: this adds "Super" to the beginning of the mod element's name.
            return { name = "Super " .. info.name }
        end
    )
    mcreator:showMessage("Modified " .. #changed .. " mod elements.", "info", "Edit Complete") -- This shows a dialog box
end
