# LuaCreator - Lua Scripting in MCreator!


LuaCreator is a powerful utility plugin that adds one very useful feature: the ability to create scripts using Lua to interface with your workspace, allowing you to automate repetitive tasks, dynamically create textures and elements, batch-edit many mod elements at once, and modify your workspace in ways you never could before. It includes a built-in code editor, script dashboard, rich API, open-source code so you can see exactly how it works, and support for editing scripts externally. The plugin saves a local history checkpoint before running scripts, so you can revert back if something goes wrong.



To get started, create a new script with one of the Example templates. These templates detail how the main API functions work and are a good place to learn how LuaCreator works. Also be sure to check out any Demo templates, as these provide good examples of what LuaCreator can do. 

Since 1.3, plugins and users can add new script templates with .lua files in the `templates/lua_scripts` directory, and specify their display name with `-- @templatename <display name>` in the first 15 lines of the file. 

Want to find new scripts to use? Check out the [LuaCreator Script Exchange](https://mcreator.net/forum/125895/luacreator-script-exchange)! There also exists the [Main API Reference](https://github.com/LordZintick/LuaCreator/wiki/Main-API-Reference) on the GitHub wiki, which contains an exhaustive list of all functions in the current API, along with their signatures and usages.

If you have found any bugs or have any suggestions for new features, feel free to submit an issue on GitHub or put it in the comments here, though note that GitHub is the better place for issues so that I can see them easier.



It is recommended to have a copy of the source code of MCreator to easily see the values in the different mod elements, as it will make it much easier to configure new mod elements with the mcreator:addElement() method. This method uses reflection to directly modify values, so type the exact name of the field in the config. Once you have the source code, search up "Item," "Block," "Recipe," etc. to find their class and configuration fields. 

You can also view these element classes on the [MCreator Source GitHub](https://github.com/MCreator/MCreator/tree/master/src/main/java/net/mcreator/element/types). As for the Lua API, I have a wiki hosted on GitHub that documents this API: https://github.com/LordZintick/LuaCreator/wiki. 

For mod elements that need a Blockly XML string, you can make an element manually, then find the .mod.json file in the /elements/ folder of your workspace and copy in the XML string. You can then transform it and modify the values in it as needed.


This plugin is completely drop-in, and can be added to or removed from any workspace without causing any errors. This also means it works with any Minecraft version or mod loader. I have not tested this with Bedrock Addons, but I'm guessing it should work there as well. The scripts can also be edited externally, but make sure to click the "Reload Scripts" button so it reflects your changes. Scripts are stored in the `/.luacreator/scripts` folder within your workspace.

> [!IMPORTANT]
> Read this before downloading!<br>
> The scripts are provided with the same API that normal scripts executed by the native Lua parser/compiler can use!<br>
> This includes system-access operations that could cause unwanted things to happen to your computer.<br>
> I am not responsible for any issues that arise from scripts run from my plugin; it is solely your responsibility to verify that scripts are from a reputable source and do not contain malicious code.<br>
> **You have been warned!**

**This plugin was NOT made using AI.**<br>
Have fun empowering your modding ability with Lua! Thank You!
