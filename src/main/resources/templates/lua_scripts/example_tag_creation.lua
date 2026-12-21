-- @templatename Example: Tag Creation

function run()
    local tagID = mcreator:createTag( -- This defines a new tag.
        "items", -- This is the type of tag it is, e.g. "items," "blocks," "entities," etc.
        "mod:cool_ingots", -- This is the identifier for the tag. For mod tags, the "mod:" namespace should be used, not your actual mod ID.
        {
            "CUSTOM:RedIngot",
            "Items.IRON_INGOT" -- This is a list of elements in the tag. Custom elements are prefixed with CUSTOM:, while vanilla elements use Items. and Blocks. with uppercase underscored names.
        } -- This is a list of elements in the tag. Custom elements are prefixed with CUSTOM:, while vanilla elements use Items. and Blocks. with uppercase underscored names.
    )
    mcreator:showMessage("Added new tag: " .. tagID, "info", "Tag Creation Complete") -- This shows a dialog
end