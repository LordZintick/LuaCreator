-- @templatename Example: Texture Creation

function run()
    local texName = mcreator:createTexture( -- This function creates a new texture. This returns the name if successful.

        "item", -- The type of texture, e.g. "item," "block," "screen," etc.
        "red_ingot", -- The name of the texture. Only use lowercase letters.

        { -- This is a table configuring the image.
            width = 16, height = 16, -- The width and height default to 16, but you can also define them manually.

            -- A base texture can be defined like this: base = "<texture name>".
            -- This will clone the base texture and then apply the layers on top of it.
            -- Base textures can also be defined in each layer.

            layers = { -- This list defines the layers to create or add to the base texture.
                { -- Here's a sample layer object.
                    template = "ingot_bright", -- Here you can define a template to recolor. This is optional.
                    color = "#FF0000", -- You can specify a #RRGGBB hex color or a #AARRGGBB hex color to color the template.

                    -- You can also change the pixels in the image manually using this property:
                    -- transform = function(context) ...
                    -- The context object has fields for the width (w) and height (h) of the image,
                    -- the x and y of the pixel, and the a, r, g, and b values.
                    -- This function returns a 4-element list containing the a, r, g, and b values. Example: {255, 255, 0, 0}.
                }
            }
        }
    )
    mcreator:showMessage("Added new texture: '" .. texName .. "'", "info", "Texture Creation Complete") -- This shows a dialog box
end