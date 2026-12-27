# Screenshots

This directory holds **real** screenshots captured from Northbeam Studio running on a physical Android device.

No fabricated, rendered, or generated images are presented as actual application captures.

## Adding screenshots

1. Run the app on a physical device (reference: Samsung Galaxy A17 4G, SM-A175F).
2. Capture the screen with `adb shell screencap -p /sdcard/northbeam-1.png` or the device screenshot shortcut.
3. Copy the PNG here with descriptive names, for example:
   - `01-studio.png` — Studio tab (preview + broadcast details)
   - `02-destinations.png` — Manual RTMP/RTMPS destination setup
   - `03-scenes.png` — Scene list
   - `04-settings.png` — Settings
   - `05-device.png` — Device capability probe
4. Add a short caption in the main `README.md` screenshots section linking each file.

Do not commit screenshots containing real stream keys, account names, or private data.
