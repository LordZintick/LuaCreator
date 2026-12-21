-- @templatename Example: Complex Input

function run()
    local results = mcreator:openComplexInputDialog( -- This opens a custom input dialog.
        "Complex Input Demo", -- This is the title of the window.
        { -- This is a table of elements
            { -- Input elements can be defined as subtables
                type = "label",                                       -- All elements require a "type" field for their type. Types are listed below.
                text = "This is an example of complex input dialogs!" -- Other fields are defined based on the type.
            },
            "",          -- This creates a line break.
            "text_input" -- Some types don't require other parameters and can just be defined as a string.

            -- There are many types of UI elements you can use:
                       			-- An empty string or invalid type creates a separator.
                       			-- "label" makes a text label. "text" defines the text shown.
                       			-- "text_input" makes a text input field. "text" (optional) defines the starting text.
                       			-- "number" makes a number selector spinner box.s
                       			--   -  "min" (optional) defines the minimum value.
                       			--   -  "max" (optional) defines the maximum value.
                       			--   -  "value" (optional) defines the starting value.
                       			--   -  "step" (optional) defines the step amount.
                       			-- "creative_tabs" makes a creative tab list selector.
                       			-- "item" or "block" makes a item/block selector, respectively.
                       			-- More will be added in the future, so this is just a few of the input types.
        } -- This is a table of elements
    )
    if #results == 0 then return end -- If the user pressed cancel or closed the dialog, results is empty, but it is never nil.

    -- The function returns a list of all values input by the user, skipping labels and separators.
    mcreator:showMessage("You inputted: " .. results[1], "Complex Input Demo", "info") -- This shows a dialog.
end