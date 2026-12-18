# LuaCreator - Lua Scripting in MCreator!

LuaCreator is a powerful utility plugin that adds one very powerful feature: the ability to create scripts using Lua to interface with your workspace, allowing you to automate repetitive tasks, dynamically create textures and elements, batch-edit many mod elements at once, and modify your workspace in ways you never could before. It includes a built-in code editor, script dashboard, rich API, open-source code so you can see exactly how it works, and support for editing scripts externally.

To get started, create a new script with one of the Example templates. These templates detail how the main API functions work and are a good place to learn how LuaCreator works. Also be sure to check out any Demo templates, as these provide good examples of what LuaCreator can do. If you have found any bugs or have any suggestions for new features, feel free to submit an issue on GitHub or put it in the comments here, though note that GitHub is the better place for issues so that I can see them easier.

It is recommended to have a copy of the source code of MCreator to easily see the values in the different mod elements, as it will make it much easier to configure new mod elements with the mcreator:addElement() method. This method uses reflection to directly modify values, so type the exact name of the field in the config. Once you have a copy, search up "Item," "Block," "Recipe," etc. to see their configuration fields.

This plugin is completely drop-in, and can be added to or removed from any workspace without causing any errors. This also means it works with any Minecraft version or mod loader. The scripts can also be edited externally, but make sure to click the "Reload Scripts" button so it reflects your changes. Scripts are stored in the "/.luacreator/scripts" folder within your workspace.

Extremely Important! Read this before downloading! The scripts are provided with the same API that normal scripts executed by the native Lua parser/compiler can use! This includes system-access operations that could cause unwanted things to happen to your computer. I am not responsible for any issues that arise from scripts run from my plugin; it is solely your responsibility to verify that scripts are from a reputable source and do not contain malicious code. You have been warned!

Have fun empowering your modding ability with Lua! Thank You!
