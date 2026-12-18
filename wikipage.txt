# Main Lua API Reference

Format:
\<return type, or void if none\> \<method name\>(\<parameters\>) - \<description of what it does\>

Notes:
* For all places where an item, block, creative tab, or other element is needed or provided, it is provided as a string ID. Custom elements are CUSTOM:<element name>, while vanilla elements are Items.<ITEM_ID> or Blocks.<BLOCK_ID> respectively. Creative tabs are all uppercase and may be named differently than their display names. If needed, you can view the MCreator source code to see exactly what the different elements are called, or use printing to see it.
* Colors can be defined as either strings of #RRGGBB or #AARRGGBB hex codes, or as a table structured like this {a = \<alpha\>, r = \<red\>, g = \<green\>, b = \<blue\>}.

***

## Mod Element Control
$`\color{#008000}{\textsf{\textbf{string addElement(typeName: string, name: string, config: table)}}}`$ - Adds a new element to the workspace. The `typeName` is a case-insensitive identifier for the mod element type, as defined in [ModElementTypeLoader](https://github.com/MCreator/MCreator/blob/master/src/main/java/net/mcreator/element/ModElementTypeLoader.java). The `config` table is a table that is used to configure the new mod element. It has one predefined field: `override` which decides what to do if a mod element with the specified name already exists: if it is true, the previous element will be deleted, and the new one will override it. If it is false, an error will be thrown if a previous mod element exists.

The other values in this table are directly applied to fields in the element class via reflection. You may want to inspect the MCreator source code, specifically the [net.mcreator.element.types](https://github.com/MCreator/MCreator/tree/master/src/main/java/net/mcreator/element/types) package, to find the exact field names of different element types.

$`\color{#008000}{\textsf{\textbf{string? removeElement(name: string)}}}`$ - Removes a mod element with the specified name and returns the name of said element, if it exists.

***

## Conditions
$`\color{#008000}{\textsf{\textbf{boolean hasModElement(name: string)}}}`$ - Gets whether a mod element exists in the workspace.

$`\color{#008000}{\textsf{\textbf{boolean hasTextureTemplate(name: string)}}}`$ - Gets whether a texture template exists in any plugins or the user template directory.

## Predicate Matchers
$`\color{#008000}{\textsf{\textbf{table removeMatching(predicate: function(info: table): boolean)}}}`$ - Removes all mod elements where `predicate` returns true on them. The `info` table is a table of all the current fields within the element, alongside `_elementName` (the mod element's name) and `_elementType` (the mod element's type). Returns a table of all elements removed.

$`\color{#008000}{\textsf{\textbf{table getMatching(predicate: function(info: table): boolean)}}}`$ - Gets a table of the names of all mod elements that match the specified `predicate`. `info` contains exactly the same values as `removeMatching`.
$\color{#008000}{\textsf{**table editMatching(predicate: function(info: table): boolean, patch: (function(info: table): table) | table)**}}$ - Modifies all elements that match the specified `predicate` by applying the `patch` to them. If `patch` is a function, it calls this function for every element, and modifies their fields based on the returned table in exactly the same manner as `addElement`. If `patch` is a table, it applies this table to each element directly. For both the `predicate` and the `patch`, `info` has exactly the same values as `removeMatching` and `getMatching`. Returns a list of all elements edited.

***

## Input
$`\color{#008000}{\textsf{\textbf{string? openInputDialog(prompt: string, title: string)}}}`$ - Opens an input dialog with a single text input and returns the value put in by the user, or `nil` if the user closed the dialog or pressed "Cancel."

$`\color{#008000}{\textsf{\textbf{number? openNumberPicker(prompt: string, title: string, value: number, min: double, max: double, stepSize: double)}}}`$ - Opens an input dialog with a single number picker input and returns the value put in by the user, or `nil` if the user closed the dialog or pressed "Cancel."

$`\color{#008000}{\textsf{\textbf{table openComplexInputDialog(title: string, inputs: table)}}}`$ - Opens a complex, configurable input dialog. The `inputs` parameter defines a list of input objects to add, which can be one of the following fields. Additionally, an entry can just be a string if it doesn't require any other parameters. Example: {type = "number"} can be replaced with "number"

* {type = "", <no additional fields>} - adds a line break.
* {type = "label", text: string (the text in the label)} - adds a text label.
* {type = "text_input", text: string? (the initial text in the input)} - adds a text input box.
* {type = "number", min: number? (the minimum value), max: number? (the maximum value), value: number? (the starting value), step: number? (the step size)} - adds a number chooser.
* {type = "creative_tabs", <no additional fields>} - adds a creative tab list picker.
* {type = "item", <no additional fields>} - adds an item picker.
* {type = "block", <no additional fields>} - adds a block picker.
* {type = "color", color: string? | table? (the starting color, either as a hex code or an ARGB table)} - adds a color picker with an optional starting color.

This method returns a list table containing values from each of the inputs in order, skipping over inputs like line breaks and labels that are not actually inputs. The types of values depends on the input: number for the number picker, an ARGB table for a color picker, a list table of tab IDs for the creative tab picker, and strings everywhere else.

***

## Resource Creation
$`\color{#008000}{\textsf{\textbf{string createTag(type: string, identifier: string, values: table?)}}}`$ - Creates a new tag in the workspace with the specified `identifier` and storing the specified `type` of item. `values` can be defined to pre-populate the table with entries, but said entries must be string IDs. Returns the `identifier`.

$`\color{#008000}{\textsf{\textbf{string createTexture(textureTypeName: string, name: string, opts: table)}}}`$ - Creates a new texture resource of the specified `type` and with the specified `name`. `opts` are used to define the texture, and contain the following values:

* width (optional, defaults to 16) - the width of the texture.
* height (optional, defaults to 16) - the height of the texture.
* base (optional) - a base texture in the workspace that is cloned first before the `layers` are applied on top of it.
* layers - a list of layer objects defining the layers of the image.
** Each layer object is defined like this:
** template (optional) - the texture template to use for this layer.
** color (optional) - the recoloring to apply to this layer.
** transform (optional) - a function(context: table) to apply for every pixel in the layer. The `context` has:
*** w - the width of the layer.
*** h - the height of the layer.
*** x - the X position of the pixel, relative to the top-left 0, 0 pixel.
*** y - the Y position of the pixel, relative to the top-left 0, 0 pixel.
*** a - the alpha value of the pixel.
*** r - the red value of the pixel.
*** g - the green value of the pixel.
*** b - the blue value of the pixel.
** If none of these options are provided in the layer, an empty layer is created.

The method returns the name of the texture.

***

## Logging and Messages
$`\color{#008000}{\textsf{\textbf{void showMessage(message: string, title: string, type: string)}}}`$ - Shows a message box to the user with the specified `message`, and entitled with the specified `title`. The type of the dialog is defined by `type`, which can be one of: "info", "information", "warning", "warn", "error", "question", or "plain".

$`\color{#008000}{\textsf{\textbf{void info(message: string)}}}`$ - Logs a message to the log with level INFO.

$`\color{#008000}{\textsf{\textbf{void warn(message: string)}}}`$ - Logs a message to the log with level WARN.

$`\color{#008000}{\textsf{\textbf{void error(message: string)}}}`$ - Logs a message to the log with level ERROR.

***

## Miscellaneous
$`\color{#008000}{\textsf{\textbf{void runScript(name: string, methodName: string)}}}`$ - Runs a certain method from a certain other Lua script in this workspace.

***

## Suggestions or bugs?
Be sure to submit an issue on GitHub or put them in the MCreator page comments!