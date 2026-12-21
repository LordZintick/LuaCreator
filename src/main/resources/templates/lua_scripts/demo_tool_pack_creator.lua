-- @templatename Demo: Tool Pack Creator
-- DEMO PROGRAM: Tool Pack Generator
-- DESCRIPTION: A demo program for LuaCreator that creates a tool pack, exactly like the native tool.
-- AUTHOR: LordZintick

-- Prompts the user for all the input.
local function prompt()
    return mcreator:openComplexInputDialog("Tool Pack Maker", {
        { type = "label", text = "Tool Pack Name: " },
        "text_input",
        "",
        { type = "label", text = "Base Item: " },
        "item",
        "",
        { type = "label", text = "Tool Pack Color: " },
        "color",
        "",
        { type = "label", text = "Tool Pack Power: " },
        { type = "number", value = 1, step = 0.1 },
        "",
        { type = "label", text = "Tool Creative Tabs: " },
        "creative_tabs"
    })
end

-- Creates a new tool texture.
local function makeTexture(color, head, id)
    return mcreator:createTexture("item", id, {
        layers = {
            {
                template = "stick"
            },
            s { template = "tool_" .. head, color = color }
        }
    })
end

-- Retrieves a list of strings for the items in the recipe of a certain tool type and their locations.
local function getRecipeForTool(type, material)
    local normalized = string.lower(type)
    if normalized == "pickaxe" then
        return { material, material, material, "", "Items.STICK", "", "", "Items.STICK", "" }
    end

    if normalized == "axe" then
        return { material, material, "", material, "Items.STICK", "", "", "Items.STICK", "" }
    end

    if normalized == "shovel" then
        return { "", material, "", "", "Items.STICK", "", "", "Items.STICK", "" }
    end

    if normalized == "sword" then
        return { "", material, "", "", material, "", "", "Items.STICK", "" }
    end

    if normalized == "hoe" then
        return { material, material, "", "", "Items.STICK", "", "", "Items.STICK", "" }
    end
end

-- Creates a new tool recipe by tool type.
local function makeRecipe(name, type, material)
    local elemName = string.gsub(name, " ", "") .. type .. "Recipe"

    return mcreator:addElement("recipe", elemName, {
        override = true,

        recipeType = "Crafting",
        group = string.lower(name),
        unlockingItems = { material },
        craftingBookCategory = "EQUIPMENT",
        recipeSlots = getRecipeForTool(type, material),
        recipeReturnStack = "CUSTOM:" .. string.gsub(name, " ", "") .. type
    })
end

-- Tables of attack damage and speed values for different tool types.
local attackDamage = { pickaxe = 4, axe = 9, shovel = 2.25, hoe = 1, sword = 6 }
local attackSpeed = { pickaxe = 1.2, axe = 0.9, shovel = 1, hoe = 3, sword = 1.6 }

-- Creates a new tool by type.
local function makeTool(name, id, type, power, tabs)
    local normalizedType = string.lower(type)
    local elemName = string.gsub(name, " ", "") .. type
    local dmg = attackDamage[normalizedType]
    local speed = attackSpeed[normalizedType]
    local toolType = type
    if toolType == "Shovel" then toolType = "Spade" end

    return mcreator:addElement("tool", elemName, {
        override = true,

        name = name .. " " .. type,
        toolType = toolType,
        texture = id .. "_" .. normalizedType,
        creativeTabs = tabs,

        efficiency = power * 6,
        attackSpeed = speed,
        damageVsEntity = dmg,
        usageCount = power * 250,
        blockDropsTier = "IRON"
    })
end

-- The entrypoint of the program.
function run()
    -- Prompt the user
    local config = prompt()
    -- Verify that all input was entered before continuing.
    if #config < 4 then return end

    -- Retrieve config entries.
    local name = config[1]
    local base = config[2]
    local color = config[3]
    local power = config[4]
    local tabs = config[5]
    -- Create the lowercase ID with spaces replaced by underscores.
    local id = string.gsub(string.lower(name), " ", "_")

    -- First, make the textures.
    local textures = {
        makeTexture(color, "pickaxe", id .. "_pickaxe"), makeTexture(color, "axe", id .. "_axe"),
        makeTexture(color, "shovel_top", id .. "_shovel"), makeTexture(color, "hoe", id .. "_hoe"),
        makeTexture(color, "sword", id .. "_sword")
    }

    -- Next, make the tools.
    local tools = {
        makeTool(name, id, "Pickaxe", power, tabs), makeTool(name, id, "Axe", power, tabs),
        makeTool(name, id, "Shovel", power, tabs), makeTool(name, id, "Sword", power, tabs),
        makeTool(name, id, "Hoe", power, tabs)
    }

    -- Finally, make the recipes.
    local recipes = {
        makeRecipe(name, "Pickaxe", base), makeRecipe(name, "Axe", base), makeRecipe(name, "Shovel", base),
        makeRecipe(name, "Sword", base), makeRecipe(name, "Hoe", base)
    }

    -- And now, print back to the user that we finished.
    mcreator:showMessage("Tool pack creation complete! Created " .. #textures
            .. " textures, " .. #tools
            .. " elements, and " .. #recipes
            .. " recipes.", "Tool Pack Created", "info")
end