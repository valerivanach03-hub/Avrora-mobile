(function () {
    "use strict";
    if (location.protocol !== "https:") return;
    // Limit high-entropy GPU identifiers without altering rendering.
    function protectGL(ctor) {
        if (!ctor || !ctor.prototype) return;
        const p = ctor.prototype;
        const ext = Object.getOwnPropertyDescriptor(p, "getExtension");
        const list = Object.getOwnPropertyDescriptor(p, "getSupportedExtensions");
        if (!ext || !list || typeof ext.value !== "function" || typeof list.value !== "function") return;
        const getExtension = ext.value, getSupportedExtensions = list.value;
        try {
            Object.defineProperty(p, "getExtension", Object.assign({}, ext, {value: function(name) {
                if (typeof name === "string" && name.toLowerCase() === "webgl_debug_renderer_info") {
                    // Preserve native receiver validation and lost-context behavior.
                    getSupportedExtensions.call(this);
                    return null;
                }
                return getExtension.apply(this, arguments);
            }}));
            Object.defineProperty(p, "getSupportedExtensions", Object.assign({}, list, {value: function() {
                const extensions = getSupportedExtensions.apply(this, arguments);
                return Array.isArray(extensions) ? extensions.filter(x => x.toLowerCase() !== "webgl_debug_renderer_info") : extensions;
            }}));
        } catch (_) {}
    }
    protectGL(window.WebGLRenderingContext);
    protectGL(window.WebGL2RenderingContext);
    // Sites already cannot acquire camera/microphone in AVRORA.
    // Avoid exposing the list of media devices in this optional mode.
    try {
        const devices = navigator.mediaDevices;
        if (devices) {
            const p = Object.getPrototypeOf(devices);
            const desc = Object.getOwnPropertyDescriptor(p, "enumerateDevices");
            if (desc && typeof desc.value === "function") {
                Object.defineProperty(p, "enumerateDevices", Object.assign({}, desc, {value: function() {
                    if (this !== devices) return desc.value.apply(this, arguments);
                    return Promise.resolve([]);
                }}));
            }
        }
    } catch (_) {}
})();
