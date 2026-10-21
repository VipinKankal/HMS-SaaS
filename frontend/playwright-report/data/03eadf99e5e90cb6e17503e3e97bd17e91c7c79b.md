# Instructions

- Following Playwright test failed.
- Explain why, be concise, respect Playwright best practices.
- Provide a snippet of code with the fix, if possible.

# Test info

- Name: tenant-context-public.spec.js >> public tenant context does not send a stale session bearer token
- Location: e2e\tenant-context-public.spec.js:5:1

# Error details

```
Error: browser.newContext: Target page, context or browser has been closed
Browser logs:

<launching> C:\Users\vipin\AppData\Local\ms-playwright\chromium_headless_shell-1248\chrome-headless-shell-win64\chrome-headless-shell.exe --disable-field-trial-config --disable-background-networking --disable-background-timer-throttling --disable-backgrounding-occluded-windows --disable-back-forward-cache --disable-breakpad --disable-client-side-phishing-detection --disable-component-extensions-with-background-pages --disable-component-update --no-default-browser-check --disable-default-apps --disable-dev-shm-usage --disable-edgeupdater --disable-extensions --disable-features=AvoidUnnecessaryBeforeUnloadCheckSync,DestroyProfileOnBrowserClose,DialMediaRouteProvider,GlobalMediaControls,HttpsUpgrades,LensOverlay,MediaRouter,PaintHolding,ThirdPartyStoragePartitioning,BlockOriginHeaderModificationOnRedirect,AvoidCorsURLLoaderRestartOnRedirect,Translate,AutoDeElevate,OptimizationHints,NetworkTimeServiceQuerying,AimEnabled,msForceBrowserSignIn,msEdgeUpdateLaunchServicesPreferredVersion --enable-features=CDPScreenshotNewSurface --allow-pre-commit-input --disable-hang-monitor --disable-ipc-flooding-protection --disable-popup-blocking --disable-prompt-on-repost --disable-renderer-backgrounding --disable-updater-scheduler --force-color-profile=srgb --metrics-recording-only --no-first-run --password-store=basic --use-mock-keychain --no-service-autorun --export-tagged-pdf --disable-search-engine-choice-screen --unsafely-disable-devtools-self-xss-warnings --edge-skip-compat-layer-relaunch --disable-infobars --disable-search-engine-choice-screen --disable-sync --enable-unsafe-swiftshader --headless --hide-scrollbars --mute-audio --blink-settings=primaryHoverType=2,availableHoverTypes=2,primaryPointerType=4,availablePointerTypes=4 --no-sandbox --user-data-dir=C:\Users\vipin\AppData\Local\Temp\playwright_chromiumdev_profile-hhvUdL --remote-debugging-pipe --no-startup-window
<launched> pid=26004
[pid=26004][err] [1021/193246.292:ERROR:content\browser\gpu\gpu_process_host.cc:1038] GPU process launch failed: error_code=63
[pid=26004][err] [1021/193246.293:WARNING:content\browser\gpu\gpu_process_host.cc:1503] The GPU process has crashed 1 time(s)
[pid=26004][err] [1021/193246.332:ERROR:content\browser\gpu\gpu_process_host.cc:1038] GPU process launch failed: error_code=63
[pid=26004][err] [1021/193246.332:WARNING:content\browser\gpu\gpu_process_host.cc:1503] The GPU process has crashed 2 time(s)
[pid=26004][err] [1021/193246.341:ERROR:content\browser\gpu\gpu_process_host.cc:1038] GPU process launch failed: error_code=63
[pid=26004][err] [1021/193246.341:WARNING:content\browser\gpu\gpu_process_host.cc:1503] The GPU process has crashed 3 time(s)
[pid=26004][err] [1021/193246.349:ERROR:content\browser\gpu\gpu_process_host.cc:1038] GPU process launch failed: error_code=63
[pid=26004][err] [1021/193246.350:WARNING:content\browser\gpu\gpu_process_host.cc:1503] The GPU process has crashed 4 time(s)
[pid=26004][err] [1021/193246.352:ERROR:content\browser\gpu\gpu_process_host.cc:1038] GPU process launch failed: error_code=63
[pid=26004][err] [1021/193246.353:WARNING:content\browser\gpu\gpu_process_host.cc:1503] The GPU process has crashed 5 time(s)
[pid=26004][err] [1021/193246.355:ERROR:content\browser\gpu\gpu_process_host.cc:1038] GPU process launch failed: error_code=63
[pid=26004][err] [1021/193246.356:WARNING:content\browser\gpu\gpu_process_host.cc:1503] The GPU process has crashed 6 time(s)
[pid=26004][err] [1021/193246.356:FATAL:content\browser\gpu\gpu_data_manager_impl_private.cc:389] GPU process isn't usable. Goodbye.
```