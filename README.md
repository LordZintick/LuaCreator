# LuaCreator - Lua Scripting in MCreator!
LuaCreator is a powerful utility plugin that allows modders to write scripts in Lua to automate tasks in their workspaces. Scripts can create new elements, define new tags, paint new textures, edit existing mod elements, and more, and allow you to dynamically modify your workspace and automate tasks.

To get started, create a new script with one of the Example templates. These templates detail how the main API functions work and are a good place to learn how LuaCreator works.

This plugin is completely drop-in, and can be added to or removed from any workspace without causing any errors. The scripts can also be edited externally, but make sure to click the "Reload Scripts" button so it reflects your changes. Scripts are stored in the "/.luacreator/scripts" folder within your workspace.

**Extremely Important!** The scripts are provided with the same API that normal scripts executed by the native Lua parser/compiler can use! This includes system-access operations that could cause unwanted things to happen to your computer. I am not responsible for any issues that arise from scripts run from my plugin; it is your responsibility to verify that scripts are from a reputable source and do not contain malicious code. **You have been warned!**
