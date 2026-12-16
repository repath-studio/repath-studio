# Changelog

All notable user facing changes to this project will be documented here.
The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [0.4.32] - 2026-12-16

**Added**

- Easing animation actions [#258](https://github.com/repath-studio/repath-studio/pull/258)
- Multiline text element and tool [#259](https://github.com/repath-studio/repath-studio/pull/259)
- Dedicated centroid snapping option

**Changed**

- Reintroduce half major ruler lines
- Enhance performance
- Snap to nodes is enabled by default
- Source snapping points on multiselect transform are based on the united bounds
- Simplify snap indicators

**Fixed**

- Scale of translated svg
- Regular polygon bbox
- Focus state updates when canvas is focused

## [0.4.31] - 2026-12-08

**Added**

- Regular polygon shape and tool [#252](https://github.com/repath-studio/repath-studio/pull/252)
- Self snapping points [#253](https://github.com/repath-studio/repath-studio/pull/253)
- Arc shape and tool [#256](https://github.com/repath-studio/repath-studio/pull/256)

**Changed**

- Generalize element transform [#254](https://github.com/repath-studio/repath-studio/pull/254)
- Tweak mobile status buttons

**Fixed**

- Custom element info popover error
- Guard against stale pointer states
- SVG export of single root SVGs

## [0.4.30] - 2026-11-28

**Added**

- Dragging multiple tree elements and reordering [#248](https://github.com/repath-studio/repath-studio/pull/248)
- Snap improvements [#249](https://github.com/repath-studio/repath-studio/pull/249)

**Fixed**

- Command dialog filtering
- Time parsing edge cases
- Negative duration on animation resize
- Animation set time

## [0.4.29] - 2026-11-20

**Added**

- Dot grid option [#245](https://github.com/repath-studio/repath-studio/pull/245)
- Customizable grid steps [#246](https://github.com/repath-studio/repath-studio/pull/246)

**Changed**

- Enhance fonts loading speed [#243](https://github.com/repath-studio/repath-studio/pull/243)
- Enhance grid performance [#244](https://github.com/repath-studio/repath-studio/pull/244)
- Enhance canvas scrollbar behavior
- Improve shortcut formatting
- Custom keyboard shortcut for toggling fullscreen mode on mac

**Fixed**

- Remove text content children when we convert elements to paths
- Preserve index on boolean operation
- Open remote url on safari
- Select parent text element after editing text data content

## [0.4.28] - 2026-10-31

**Added**

- Canvas scrollbars [#238](https://github.com/repath-studio/repath-studio/pull/238)
- Tool scoped history [#239](https://github.com/repath-studio/repath-studio/pull/239)

**Changed**

- Reduce bundle size [#240](https://github.com/repath-studio/repath-studio/pull/240)
- Enhance performance

**Fixed**

- Show auto updates toggle on desktop only

## [0.4.27] - 2026-10-24

**Added**

- Make automatic updates optional [#234](https://github.com/repath-studio/repath-studio/pull/234)
- Enhance support of text content elements [#236](https://github.com/repath-studio/repath-studio/pull/236)
- GitHub releases to discord action

**Removed**

- Custom pointer up handler from attribute inputs

**Changed**

- Preserve aspect ratio of image on trace
- Improve performance of bulk delete
- Various mobile enhancements

**Fixed**

- Panel size persist
- Recursive scaling of nested transformed children
- Index of multiple selected elements on swap parent while translating
- Render to string of brush elements
- Transform after boolean operation on elements with transformed parents
- Prevent transforming virtual elements
- Rectangle radius clamp on edit

## [0.4.26] - 2026-10-16

**Fixed**

- Import file regression
- Performance regression

## [0.4.25] - 2026-10-16

**Added**

- Import action [#230](https://github.com/repath-studio/repath-studio/pull/230)

**Removed**

- Action icon from system language and history labels

**Changed**

- Refine rotate icons and action toolbar

**Fixed**

- Command dialog scroll thumb update issue
- Boolean operation on transformed elements
- Transform attribute when converting to path
- Pivot on rotate and flip
- Bounds when stroke is not set

## [0.4.24] - 2026-10-14

**Added**

- Handle viewBox attribute [#222](https://github.com/repath-studio/repath-studio/pull/222)
- Clipboard enhancements [#225](https://github.com/repath-studio/repath-studio/pull/225)
- Enhanced text content elements [#221](https://github.com/repath-studio/repath-studio/pull/221)
- Handle transform attribute [#226](https://github.com/repath-studio/repath-studio/pull/226)
  - Rotate handle to selection (holding `Ctrl` snaps to 15° increments)
  - Popover that helps manual editing translate, rotate, scale, skew, matrix
  - Ungrouping applies the group transform to its children
  - Flip and rotate shell commands
  - Menu actions under `Object -> Transform` for
    - Rotate 90° clockwise/counterclockwise
    - Flip horizontally/vertically (`Shift+H`, `Shift+V`)

**Removed**

- Mikera core matrix dependency [#223](https://github.com/repath-studio/repath-studio/pull/223)

**Changed**

- Actions that use the `Ctrl` modifier now use `⌘` on Mac
- Holding `Shift` while using the mouse wheel inverts the scroll direction
- Grouping elements creates the group on the top common ancestor, and at the
  index of the last (top) grouped element
- Allow clearing the `multiple` attribute value using the remove button
- Show icons on select input and add linejoin icons
- Enhance labels of toggle actions on command dialog
- Enhance handle readability

**Fixed**

- Handle highlight on hover [#224](https://github.com/repath-studio/repath-studio/pull/224)
- Finalize selection on right click
- Incorrect bounds from `defs` removed

## [0.4.23] - 2026-10-02

**Added**

- Native context menu on desktop for editable areas and highlighted text c
- App db migrations [#217](https://github.com/repath-studio/repath-studio/pull/217)
- Keyboard shortcut enhancements [#218](https://github.com/repath-studio/repath-studio/pull/218)
- Path as title on mouse over document tab when available
- Snap points to mobile drawer

**Removed**

- Short name from app manifest

**Changed**

- Improved snapping point caching strategy
- Show tool options on mobile
- Mobile drawer is draggable by its handle only

**Fixed**

- Permitted content of descriptive elements
- Print on desktop by encoding content
- Clear brush on deactivate
- Add default hue slider value

## [0.4.22] - 2026-09-25

**Added**

- Python completions and docs through Jedi [#210](https://github.com/repath-studio/repath-studio/pull/210)
- JavaScript docs through typescript [#211](https://github.com/repath-studio/repath-studio/pull/211)
- Confirmation dialog on shell paste [#212](https://github.com/repath-studio/repath-studio/pull/212)
- Custom color picker component [#213](https://github.com/repath-studio/repath-studio/pull/213)
- Missing translations

**Removed**

- User scalable meta tag
- Action icon duplicates
- Guide toll action and action group

**Changed**

- Improve initialization process [#208](https://github.com/repath-studio/repath-studio/pull/208)
- Color picker enhancements [#214](https://github.com/repath-studio/repath-studio/pull/214)
- Command dialog style improvements
- Mobile toolbar enhancements
- Make text selectable on toaster

**Fixed**

- Drop to open file
- Terminate worker after trace
- Prevent snapping to children of selected parents and enable snapping by default
- Font-style description and update method
- Ignore canvas on fill

## [0.4.21] - 2026-09-11

**Added**

- History tree labels toggle [#202](https://github.com/repath-studio/repath-studio/pull/202)
- Clickable shell output items [#205](https://github.com/repath-studio/repath-studio/pull/205)

**Changed**

- Upgrade to CodeMirror 6 [#169](https://github.com/repath-studio/repath-studio/pull/169)
- Internationalization enhancements [#201](https://github.com/repath-studio/repath-studio/pull/201)
- Replace bootstrap build with sci [#203](https://github.com/repath-studio/repath-studio/pull/203)
- Shell completions and docs enhancements [#204](https://github.com/repath-studio/repath-studio/pull/204)

**Fixed**

- Paste styles when attribute of target is not set
- Python shell initialization on desktop app

## [0.4.20] - 2026-08-30

**Added**

- Open document from file association or from a command line argument and
  prevent multiple app instances [#199](https://github.com/repath-studio/repath-studio/pull/199)

**Changed**

- Enhance snapping points node performance

## [0.4.19] - 2026-08-27

**Added**

- Configurable keyboard shortcuts [#170](https://github.com/repath-studio/repath-studio/pull/170)
- Missing actions to command dialog [#175](https://github.com/repath-studio/repath-studio/pull/175)
- Autocomplete on attributeName of animations and use translated text on
  attribute info popover [#186](https://github.com/repath-studio/repath-studio/pull/186)
- Motion path creation action [#193](https://github.com/repath-studio/repath-studio/pull/193)
- Error notification on invalid local configuration
- Toggle developer tools action

**Removed**

- Tooltips on document toolbar

**Changed**

- Timeline enhancements [#191](https://github.com/repath-studio/repath-studio/pull/191)
- Make grid, ruler, and guide options document specific [#179](https://github.com/repath-studio/repath-studio/pull/179)
- Improve permitted content checks [#188](https://github.com/repath-studio/repath-studio/pull/188)
- Sort command groups by label and add translations
- Enhance font loading indicator
- Hide menubar actions on mobile
- Refine linecap icons
- Improve active action filtering

**Fixed**

- Font rendering differences on canvas by disabling font synthesis
- Font rendering within the iframe
- Unneeded shell error notifications on mobile
- Missing w3c url to allowed list
- Path command on user ns
- Rendering style attribute to string

## [0.4.18] - 2026-07-26

**Fixed**

- Schema error regression

## [0.4.17] - 2026-07-24

**Added**

- Python support and more shell related enhancements [#165](https://github.com/repath-studio/repath-studio/pull/165)
- Combine and break apart path operations [#151](https://github.com/repath-studio/repath-studio/pull/151)
- Active tool options [#153](https://github.com/repath-studio/repath-studio/pull/153)
- Extensions on tools toolbar [#154](https://github.com/repath-studio/repath-studio/pull/154)
- Focus shell action with keyboard shortcut [#143](https://github.com/repath-studio/repath-studio/pull/143)
- Transform tool options [#159](https://github.com/repath-studio/repath-studio/pull/159)
- Brush size tool option and adjust size on shift down [#161](https://github.com/repath-studio/repath-studio/pull/161)
- Smooth pencil option [#162](https://github.com/repath-studio/repath-studio/pull/162)
- Schema explorer [#164](https://github.com/repath-studio/repath-studio/pull/164)
- Dropdown that adds paths segments on edit
- Path element snapping points
- Icons for all snap options

**Removed**

- Default shortcut for eye-dropper
- Transform attribute from group element defaults
- Disabled state from mobile bottom bar

**Changed**

- Mobile drawer enhancements [#155](https://github.com/repath-studio/repath-studio/pull/155)
- Move panel toggles from bottom bar to a dropdown [#156](https://github.com/repath-studio/repath-studio/pull/156)
- Various shell enhancements [158](https://github.com/repath-studio/repath-studio/pull/158)
- Take stroke width into account when calculating bounding boxes [#163](https://github.com/repath-studio/repath-studio/pull/163)
- Allow removing the first move-to path command
- Brush to path returns an easier to manipulate path
- Use fill instead of stroke for brush elements
- Change the default fill from white to lightgray
- Enhance arm and handle colors on path editing
- Mouse over cursor of command specification button
- Clear ignored elements on escape
- Enhance ungroup disabled state
- Restrict mobile drawer dragging on handle
- Mute non default attributes and highlight label of active attributes
- Allow swapping parent of multiple selected elements on translate
- Move help text to status bar
- Enable electron rounded corners on linux

**Fixed**

- Color picker width
- Pan on pointer up action
- Group bounds, childless groups, nested groups and more
- Recurring scale
- Dropping an element on the same parent on tree
- Normalization of existing attributes
- Scaling selections that include guides
- Stroke width of ghost elements
- Stroke to path when stroke stroke-width is set
- Window resize regression on linux
- Dialog close event error

## [0.4.16] - 2026-06-19

**Added**

- Length rounding on transform
- Line numbers on codemirror
- Scale effect on handle hover
- Text hover cursor on edit mode

**Changed**

- Centroid enhancements [#146](https://github.com/repath-studio/repath-studio/pull/146)
- Improve path editing performance [#147](https://github.com/repath-studio/repath-studio/pull/147)
- Enhance element to path conversions [#148](https://github.com/repath-studio/repath-studio/pull/148)
- Enhance path segment conversions [#149](https://github.com/repath-studio/repath-studio/pull/149)
- Make length units case insensitive
- Rounded handles are not filter out on select
- Enhance about dialog
- Deactivate pencil and brush tool after draw
- Various group handling enhancements

**Fixed**

- Rectangle clamp radius to size
- Codemirror scroll and update issues
- Handle selected state
- Double movement of selected path segment controls
- Quadratic curve controls movement
- Translating quadratic controls on endpoint multiselect
- Remove segment button color on light mode
- Line-to segment creation of path tool

## [0.4.15] - 2026-06-02

**Added**

- Introduce a tool that can be used to create paths and implement editing [#137](https://github.com/repath-studio/repath-studio/pull/137)
- Path editing enhancements [#141](https://github.com/repath-studio/repath-studio/pull/141)
- Points and path editing enhancements [#144](https://github.com/repath-studio/repath-studio/pull/144)
- Angle snapping [#138](https://github.com/repath-studio/repath-studio/pull/138)
- Negative and zero scale ratio support
- Cursor on ruler hover to indicate the guide tool

**Removed**

- Default transform pan tool shortcuts
- Waiting state from d and points attribute

**Changed**

- Display loading indicator sooner
- Use default handle size for stroke width of ghost elements
- Move selected bbox to bottom
- Always round path segments to default precision

**Fixed**

- Guide tool cancel
- Prevent dropping a parent on its children
- Drag start event at the edge of edit handles
- Sentry initialization
- Text element offset on scale
- Pivot point on recursive scale
- Title-bar visibility regression

## [0.4.14] - 2025-05-02

**Added**

- Guide tool [#129](https://github.com/repath-studio/repath-studio/pull/129)
- Adjustable anchor points [#132](https://github.com/repath-studio/repath-studio/pull/132)
- Right click enhancements [#131](https://github.com/repath-studio/repath-studio/pull/131)
- Syntax highlighting to interactive shell popover docs
- Canvas fill initial value and description

**Changed**

- Enhanced action disabled state
- Persist help bar visibility state and repl mode selection

**Fixed**

- Fullscreen action availability and label
- Leftover select box on escape
- Image position on canvas click to add
- Drag start of edit tool on elements
- Minor accessibility issues
- Order of entities preservation

## [0.4.13] - 2025-04-13

**Added**

- Action registry [#119](https://github.com/repath-studio/repath-studio/pull/119)
- Action groups registry [#120](https://github.com/repath-studio/repath-studio/pull/120)
- Icon registry [#117](https://github.com/repath-studio/repath-studio/pull/117)
- Reopen last closed document action [#124](https://github.com/repath-studio/repath-studio/pull/124)
- Confirmation dialog before clearing recent documents [#122](https://github.com/repath-studio/repath-studio/pull/122),
  thanks to [Luca Magrini](https://github.com/Luca12341234)
- More default keyboard shortcuts
- Auto detect overflow of tools toolbar to switch to compact view
- Repl commands for actions and languages
- Tree and properties panel toggle on bottom toolbar

**Changed**

- Enhance dialog buttons on mobile
- Replace save with download button when filesystem is not available
- Enhance disabled state of menubar items and buttons
- Do not trigger select when right clicking on already selected tree elements
- Add hover state to panel separators
- Preserve fixed panel size on resize
- Improved touch events

**Fixed**

- Repl error message margin
- Fullscreen separator state
- Translations on home page
- Fix overflow issue on element name
- Alignment of compatibility icons
- Element tree icon size

## [0.4.12] - 2025-01-09

**Added**

- Multi-touch support [#116](https://github.com/repath-studio/repath-studio/pull/116)
- Radius handle for rect elements [#106](https://github.com/repath-studio/repath-studio/pull/106)
- Brush point editing
- Arrow key modifiers (ctrl, shift) to reduce or increase speed on transform
- Missing titles and translations
- Edit tree element label on `E` down

**Changed**

- Enhance resizable panels [#114](https://github.com/repath-studio/repath-studio/pull/114)
- Enhance readability of canvas tool overlays
- Improve keyboard accessibility of element tree
- Set default theme mode to dark

**Fixed**

- Print document on desktop
- Cached tool on cancel action
- Order of `stroke->path` keyboard shortcut
- Adding animations
- Missing `window-restored` event

## [0.4.11] - 2025-11-21

**Added**

- Language registry [#102](https://github.com/repath-studio/repath-studio/pull/102)
- Accessibility filter registry [#100](https://github.com/repath-studio/repath-studio/pull/100)
- Mobile enhancements [#95](https://github.com/repath-studio/repath-studio/pull/95)
- Menubar indicator on alt down and open menu on shortcut
- History tree legend
- Italian, Dutch, Swedish translations
- Loading icon placeholder
- Save handling on unsupported browsers
- Missing translations

**Removed**

- FPS indicator from debug info

**Changed**

- Set default theme to system
- Hide snap indicator on select mode
- Enhance popover info styles

**Fixed**

- Locked ratio when creating rect or svg elements
- Protanopia filter values
- Scaling elements with no bbox

## [0.4.10] - 2025-10-19

**Added**

- Persist file handles to open recent and save open files on future sessions [#91](https://github.com/repath-studio/repath-studio/pull/91)
- Code sign and notarize macOS build
- Auto updates
- Preview fill color on pointer over element
- Error reporting dialog
- PWA install button
- Korean and Turkish languages
- Toast notifications [#92](https://github.com/repath-studio/repath-studio/pull/92)
- Icon loading placeholder

**Removed**

- Default canvas fill attribute value

**Changed**

- Expand parent on element create
- Improve behavior of tree item label
- Hide fullscreen button on desktop app
- Hide loader on electron app
- Increase default zoom sensitivity
- Icon update
- Hide disabled commands from command panel
- Set default theme mode to system
- Simplify dialogs
- Set cursor to not-allowed when all elements are locked
- Enhance outline styles
- Show tree item prop toggles on focus
- Update boolean operation icons

**Fixed**

- Context menu escape propagation
- Various translation issues
- Update image size on image href update
- Polygon and polyline drag end

## [0.4.9] - 2025-9-4

**Added**

- Export to rasterized image formats (png, jpeg, bmp, gif, webp)
- System language option
- More languages (French, German, Spanish, Russian, Chinese, Portuguese, Japanese)
- Top level language dropdown
- Subsequent file saves support on web after loading/saving
- Opening multiple files at once on web
- Basic progressive web app (PWA) support
- Shortcuts to tooltips
- Logo to home
- Decoding and crossorigin attribute dropdown

**Removed**

- Help text on mobile

**Changed**

- Enhance on focus of attribute input
- Handle escape on transform key down
- Enhance color picker styles
- Prevent multiselect with root
- Enhance loading state
- Enhance mobile dialog styles
- Enable menubar scrolling
- Always display fullscreen toggle
- Enhance ruler pointer style
- Enhance persist error handling
- Move worker loading indicator on top of canvas

**Fixed**

- Document pan on application load
- Various language direction issues
- Attribute key normalization
- History tree jittering on pan
- Auto adjust size of canvas labels
- Codemirror theme mode, disabled state, multiple values
- Adjusted point of polygon and polyline
- Focus on text create
- SVG pointer down event

## [0.4.8] - 2025-7-3

**Added**

- Internationalization support [#87](https://github.com/repath-studio/repath-studio/pull/87)
- Initial attribute value support
- Reintroduce FPS component
- Core attributes to container elements

**Changed**

- Font enhancements [#84](https://github.com/repath-studio/repath-studio/pull/84)
  - Converting text elements to paths works on web
  - Noto Sans bundled with the app
  - Text elements without a font family set can be converted to paths
  - Font weight filtering based on the selected font-family also works on web
  - Improved scaling of text elements
- Persist enhancements [#86](https://github.com/repath-studio/repath-studio/pull/86)
  - Persisting is not constrained to local storage limitations
  - Some loading issues on we are now fixed
- Tool enhancements [#85](https://github.com/repath-studio/repath-studio/pull/85)
  - Preview attributes while creating elements
  - Disable attributes while modifying elements
- Enhance performance
- Enhance cursors
- Enhance button styles
- Increase handle size

**Fixed**

- Refresh bbox on set parent
- Various precision issues
- Multi-selection label
- Stop propagation of escape on various cases
- XML view id console warnings

## [0.4.7] - 2025-5-17

**Changed**

- Set label cursor to text only when the item is selected
- Move help messages over canvas
- Simplify and improve performance of tests
- Enhance close button styles
- Enhance pan help messages

**Fixed**

- Accessibility issues
- Polygon and polyline description
- loadURL on windows

## [0.4.6] - 2025-5-7

**Added**

- Clipboard-write error handling
- Ellipse area method
- Animation icons

**Removed**

- cljs-ajax dependency

**Changed**

- Stroke width of bounding box
- Enhanced history preview
- Unlock element on create/copy/duplicate
- Svg tree label font weight

**Fixed**

- Recenter to dom rect
- Adjusted bounds on nested containers
- Multiple image selection error
- Timeline animations
- Saved and close event
- Simplify history drop-rest
- Persist effect
- Image tool drag end
- Browser compatibility overflow
- Drag start on canvas
- Grid index

## [0.4.5] - 2024-11-05

**Added**

- Snap while creating or measuring elements
- Snap labels
- Highlight snapped object

**Changed**

- Normalize all element attributes
- Improve snap performance
- Enhance readability of debug overlay
- Hide bounding corner handles while scaling

**Fixed**

- Snap with locked proportions or restricted direction
- Icon on home page
- Path manipulation actions
- Fill tool
- Pan to element

## [0.4.4] - 2024-10-14

**Added**

- Icons to element tree
- Select element range on tree shift click
- Default font weights

**Removed**

- Blocking loader

**Changed**

- Enhance performance
- Enhance readability of attribute info
- Enhance scale behavior

**Fixed**

- Multiselect on tree
- Fill/stroke picker offset
- Keyboard navigation on element tree
- Form input width
- Disabled state of font family popover

## [0.4.3] - 2024-09-23

**Added**

- Font preview on font select
- Persisting snap options
- System language
- Initial attr value for browsers
- Portfolio
- Default document title on save dialog

**Removed**

- Dropper error message
- Id, title and saved from saved documents

**Changed**

- Enhance brush cursor
- Enhance square-handle styles
- Simplify select messages
- Enhance attribute info on browsers
- Persist the last history state only
- Performance enhancements

**Fixed**

- Document migration
- Local storage clear and relaunch
- Mobile pointer events
- Deleting text element when there is no content
- Avoid creating empty paths after bool operation
- Persist on canvas zoom
- Mobile app height
- Clearing temp element on deactivation
- Multiple file load
- Saved indicator
- Disabled state on attributes
- Minor icon issues

## [0.4.1] - 2024-08-30

**Added**

- Document migrations

**Changed**

- Switch to uuids

## [0.3.0] - 2024-08-29

**Added**

- System font select on supported browsers
- Auto center on resize
- Document templates and icons to home
- Print document
- Missing icons
- Scaling children while holding alt
- Persist documents on local storage
- Version to db and clear storage on incompatible versions

**Removed**

- Sentry integration

**Changed**

- Use `:id` instead of `:key` to avoid shadowing
- Enhance image performance
- Scrollbars
- Enhance mobile view
- Enhance tool messages
- Enhance recent view on home
- Reduce auto-pan threshold
- Update CONTRIBUTING
- Enhance error handling

**Fixed**

- Auto center on load
- Attributes of multiple selected elements
- Select all
- Title-bar saved indicator
- Brush bounds
- Style attribute on render to string
- Eye dropper tool
- Dynamic snap threshold based on zoom level
- Dialog title accessibility
- Set parent locked condition
- Group element bounds

## [0.2.13] - 2024-08-13

**Added**

- Copy to system clipboard
- System theme option
- Spec validation
- Various icons
- Per tag attribute dispatch
- Font family attribute search
- Font weight attribute dropdown

**Changed**

- Small icons eliminated
- Minor mobile fixes
- Default panel sizes
- Document saved info
- Enhance attribute info card

**Fixed**

- Deleting nested selected elements
- Group index
- Fullscreen event listener
- String drop to canvas
- Dialog markup
- Recent documents order
- Image trace
- Initial value and disabled state of attribute

## [0.2.12] - 2024-07-31

**Added**

- Multiple dialogs support
- Disabled state of menubar items
- Stroke attribute to line

**Removed**

- Resize handles of tree and properties panel
- Ruler lock button

**Changed**

- Enhance item tree arrow handling
- Enhance untitled document handling
- Enhance dialog a11y
- Enhance closing multiple unsaved documents
- Move status text to canvas
- Use setPointerCapture to maintain cursor styles

**Fixed**

- Brush pressure
- Window document title
- Parent element after boolean operation
- Element tree overflow
- Pointer leave on element tree

## [0.2.11] - 2024-06-19

**Removed**

- Image triangulation

## [0.2.10] - 2024-06-19

**Added**

- Various icons

**Removed**

- kibit development dependency

**Changed**

- Project name
- Simplify light theme

**Fixed**

- Selection on animate
- Paste in place selection
- Parent of pasted elements
- Saved document subs
- Popover arrow
- Attribute grid styles

## [0.2.9] - 2024-04-22

**Added**

- Image tracing
- Image triangulation
- SVG import
- Snap options
- Path manipulations (simplify, smooth, flatten, reverse)
- Brush circle pointer
- Open document on drop
- Various icons
- Web workers and loading indicator

**Removed**

- Element-to-path dependency
- Tooltip arrow

**Changed**

- Allow selecting svg elements on drag
- Enable chromium devtools on prod
- Enhance focus styles
- Rearrange toolbars and menus
- Move tool help text to statusbar
- Enhance a11y
- Enhance performance

**Fixed**

- Set-zoom event
- Render to string
- Default modal focus
- Text element creation
- Point parsing
- Prevent copying empty selection
- Recent documents on home

## [0.2.8] - 2024-04-09

**Added**

- Snapping to points
- Image drop
- Export for browsers
- Open and download file for legacy browsers
- Multi-select on file open

**Changed**

- File association
- Enhanced error notifications and dialogs
- Replaced shortcuts with command dialog
- Remove ctrl from multiselect

**Fixed**

- Tree item double click area
- Attribute order
- Prevent default on canvas

## [0.2.7] - 2024-03-15

**Fixed**

- Image sources
- Shortcuts
- Git version

## [0.2.6] - 2024-03-15

**Added**

- Keyboard shortcuts dialog
- About dialog
- Close and save confirmation dialog
- Command button to menubar
- Path editing (wip)

**Changed**

- Enhance command dialog
- Refine shortcuts
- Refactor toolbar styles
- Enhance popovers

**Fixed**

- Menu order
- Dot icon

## [0.2.5] - 2024-03-05

**Added**

- Recent documents to home page
- close saved and containing directory actions to document menu
- Disabled state on context menu items
- Documents menu

**Changed**

- Rename frame events
- Enhance slider
- Enhance window controls
- Enhance file operations

**Fixed**

- Nil recent paths
- App icon margin
- Undo/redo dom structure
- Select content max height
- Setting parent of non-existing element
- Missing default element attrs
- Window keyboard listeners

## [0.2.4] - 2024-03-03

**Added**

- Support save/load file on supported browsers
- Recent open documents
- Pull request template

**Changed**

- Enhance home page
- Enhance undo/redo styles

**Fixed**

- Document title

## [0.2.3] - 2024-03-01

**Fixed**

- Electron log
- Electron reloader
- Default panel size

## [0.2.2] - 2024-03-01

**Added**

- File save/load
- Auto reload on main changes

**Changed**

- Url handling
- Refactor element to path

**Fixed**

- History tree rendering
- Element selection

## [0.2.1] - 2024-02-26

**Changed**

- Logo

**Fixed**

- Resizable panels

## [0.2.0] - 2024-02-22

**Added**

- Timeline module
- History tree module
- Notification module
- Error boundary component
- Pressure-sensitive brush tool
- Select similar objects
- Multi-element resize on anchor point
- Theme switch
- Persist workspace configuration
- Introduce centroid (wip)
- Translation module (wip)

**Removed**

- Page element
- Most google closure deps
- Fluentui dependency

**Changed**

- UI rewrite
- Extended refactoring
- Enhance all tools
- Enhance menubar
- Enhance user repl commands

**Fixed**

Too many fixes to list.

## [0.1.3] - 2022-05-09

**Added**

- deps.edn to add de-dupe dependency
- matrix chat to README.md
- new page button action
- overlay color
- element selection to document history
- history icon and button
- XML view and code icon
- double-click multimethod
- select drag-end default case
- shape functions to user namespace
- edit multimethod and state
- select-box component
- multi-element scaling support

**Changed**

- history select background
- xml and history moved under documents
- package upgrades
- page element and render to string method
- radius calculation
- attribute module refactoring
- dropper tool refactoring
- rotate, history, ungroup icons
- cancel event enhanced
- maintain default state on zoom, pan, ruler
- banner image
- bound operations refactoring
- scale multimethod
- move state renamed
- zoom tool enhanced

**Removed**

- selected method to fix a build error
- mouse over canvas flag
- xml-formatter dependency
- mouse click simulation from canvas

**Fixed**

- default background value of page
- render to string method
- update codemirror on value change
- export to svg
- bounds and size visibility
- align method
- select tool

## [0.1.2] - 2022-04-09

**Added**

- out of canvas mouse tracking and and auto-panning
- active document interceptor
- clj-holmes.yml
- CONTRIBUTING.md
- help function to user namespace
- animation icons

**Changed**

- events and subs
- bcd svg spec
- bounds multimethod
- upgrade electron
- drag-end method of select tool
- move multimethod renamed to translate
- transform method simplified
- README.md

**Fixed**

- ellipse translate method

## [0.1.1] - 2022-03-19

**Added**

- document title to app header
- paste in position
- multiple commands to user namespace
- right click check
- ungroup event
- ruler tool
- fill keyboard shortcut
- keyboard shortcuts for multiple tools
- dropper tool

**Removed**

- reagent and re-frame from bootstrap entries
- re-frame events from repl completions
- path button

**Changed**

- import/export buttons disabled
- hide browser compatibility data
- mouse event simplified
- button styles
- dropper tool
- image tool
- packages upgraded

**Fixed**

- monospace font
- drag page method
- delete and ungroup methods
- shortcuts order
- no accessibility filter selection
- zoom validation

## [0.1.0] - 2022-03-6

**Added**

- Initial proof of concept.
