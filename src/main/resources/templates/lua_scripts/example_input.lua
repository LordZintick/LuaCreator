-- @templatename Example: Input

function run()
    local pattern = mcreator:openInputDialog( -- This opens an input dialog box. It returns the input the user gave.
        "Input the pattern to search for:", -- This is the prompt shown to the user.
        "Rename Elements" -- This is the title of the dialog box.
    )
    local nameTemplate = mcreator:openInputDialog( -- Here's another example.
        "Input the new name for items; use ${name} for the old name:",
        "Rename Elements"
    )
    if pattern == nil or nameTemplate == nil then return end -- In case they canceled one of them.

    -- Here's an example usage that uses mcreator:editMatching() to rename elements.
    -- See the Example: Edit Elements template for how this works.

    local edited = mcreator:editMatching(function (info)
        return string.find(info.name, pattern, 1, true) ~= nil
    end,
        function (info)
            local newName = nameTemplate:gsub("%${name}", (info.name:gsub("%%", "%%%%")))
            return { name = newName }
        end)

    mcreator:showMessage("Renamed " .. #edited .. " elements.", "Renaming Complete", "info") -- This shows a dialog box.
end