package com.rakibtech.xrbrowser.engine

import com.rakibtech.xrbrowser.data.model.BrowserProfile
import com.rakibtech.xrbrowser.data.model.ProxyConfig
import com.rakibtech.xrbrowser.data.model.WebRtcMode

object FingerprintScriptBuilder {

    private fun jsString(value: String): String = buildString(value.length + 2) {
        append('"')
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '\u2028' -> append("\\u2028")
                '\u2029' -> append("\\u2029")
                else -> if (ch.code < 0x20) {
                    append("\\u%04x".format(ch.code))
                } else {
                    append(ch)
                }
            }
        }
        append('"')
    }

    fun normalizeDeviceMemoryGb(rawGb: Int): Int = when {
        rawGb <= 1 -> 1
        rawGb <= 2 -> 2
        rawGb <= 4 -> 4
        else -> 8
    }

    fun normalizeHardwareConcurrency(rawCores: Int): Int {
        val clamped = rawCores.coerceIn(2, 32)
        return if (clamped > 2 && clamped % 2 == 1) clamped - 1 else clamped
    }

    fun sanitizeUserAgent(rawUa: String): String = rawUa
        .replace("; wv)", ")")
        .replace("; wv;", ";")
        .replace(Regex("""\s+Version/\d+(\.\d+)*\s+(?=Chrome/)"""), " ")

    fun isChromiumProfile(userAgent: String, browserSummary: String): Boolean {
        if (browserSummary.contains("Firefox", ignoreCase = true) ||
            userAgent.contains("Firefox/", ignoreCase = true)
        ) {
            return false
        }
        if (browserSummary.contains("Safari", ignoreCase = true) &&
            !userAgent.contains("Chrome/", ignoreCase = true) &&
            !userAgent.contains("Edg/", ignoreCase = true) &&
            !userAgent.contains("Chromium/", ignoreCase = true)
        ) {
            return false
        }
        return userAgent.contains("Chrome/", ignoreCase = true) ||
            userAgent.contains("Edg/", ignoreCase = true) ||
            userAgent.contains("Chromium/", ignoreCase = true) ||
            browserSummary.contains("Chrome", ignoreCase = true) ||
            browserSummary.contains("Edge", ignoreCase = true)
    }

    private fun extractChromeFullVersion(ua: String): String {
        val edgeMatch = Regex("""Edg/([\d.]+)""").find(ua)?.groupValues?.getOrNull(1)
        val chromeMatch = Regex("""Chrome/([\d.]+)""").find(ua)?.groupValues?.getOrNull(1)
        return edgeMatch ?: chromeMatch ?: "134.0.0.0"
    }

    private fun extractChromeMajorVersion(ua: String): String =
        extractChromeFullVersion(ua).substringBefore(".").ifBlank { "134" }

    private fun resolveClientHintsPlatform(profile: BrowserProfile): String = when {
        profile.osSummary.contains("Windows", ignoreCase = true) || profile.platform.contains("Win", ignoreCase = true) -> "Windows"
        profile.osSummary.contains("macOS", ignoreCase = true) || profile.platform.contains("Mac", ignoreCase = true) -> "macOS"
        profile.osSummary.contains("Android", ignoreCase = true) || profile.userAgent.contains("Android", ignoreCase = true) -> "Android"
        profile.osSummary.contains("iOS", ignoreCase = true) || profile.osSummary.contains("iPadOS", ignoreCase = true) -> "iOS"
        profile.osSummary.contains("Linux", ignoreCase = true) -> "Linux"
        else -> if (profile.isDesktop) "Windows" else "Android"
    }

    private fun resolvePlatformVersion(profile: BrowserProfile): String {
        val osNum = Regex("""(\d+(?:\.\d+)*)""").find(profile.osSummary)?.groupValues?.getOrNull(1)
        val platform = resolveClientHintsPlatform(profile)
        return when (platform) {
            "Windows" -> if (osNum?.startsWith("11") == true) "15.0.0" else "10.0.0"
            "macOS" -> (osNum ?: "15.3").let { if (it.count { ch -> ch == '.' } == 1) "$it.0" else it }
            "Android" -> (osNum ?: "15").let {
                when (it.count { ch -> ch == '.' }) {
                    0 -> "$it.0.0"
                    1 -> "$it.0"
                    else -> it
                }
            }
            else -> "6.5.0"
        }
    }

    /**
     * Profile a tab should present when its desktop toggle differs from the profile's own
     * form factor. Mirrors what real browsers do for "Request desktop site": the same engine
     * and version, with the platform part of the user agent swapped.
     */
    fun profileForDesktopMode(profile: BrowserProfile, desktopMode: Boolean): BrowserProfile {
        if (desktopMode == profile.isDesktop) return profile
        val ua = sanitizeUserAgent(profile.userAgent)
        val chromeVersion = Regex("""(?:Chrome|CriOS)/([\d.]+)""").find(ua)?.groupValues?.getOrNull(1)
        val safariVersion = Regex("""Version/([\d.]+)""").find(ua)?.groupValues?.getOrNull(1)
        val firefoxVersion = Regex("""(?:Firefox|FxiOS)/([\d.]+)""").find(ua)?.groupValues?.getOrNull(1)
        val isApple = ua.contains("iPhone") || ua.contains("iPad") || ua.contains("iPod") || ua.contains("Macintosh")
        val isFirefox = ua.contains("Firefox/")

        return if (desktopMode) {
            when {
                isApple && !ua.contains("CriOS/") -> profile.copy(
                    userAgent = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 " +
                        "(KHTML, like Gecko) Version/${safariVersion ?: "17.5"} Safari/605.1.15",
                    platform = "MacIntel",
                    osSummary = "macOS 10.15.7",
                    isDesktop = true,
                )
                isFirefox -> profile.copy(
                    userAgent = "Mozilla/5.0 (X11; Linux x86_64; rv:${firefoxVersion ?: "128.0"}) " +
                        "Gecko/20100101 Firefox/${firefoxVersion ?: "128.0"}",
                    platform = "Linux x86_64",
                    osSummary = "Linux",
                    isDesktop = true,
                )
                else -> profile.copy(
                    userAgent = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) " +
                        "Chrome/${chromeVersion ?: "131.0.0.0"} Safari/537.36",
                    platform = "Linux x86_64",
                    osSummary = "Linux",
                    isDesktop = true,
                )
            }
        } else {
            when {
                isApple && chromeVersion == null -> profile.copy(
                    userAgent = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_5 like Mac OS X) AppleWebKit/605.1.15 " +
                        "(KHTML, like Gecko) Version/${safariVersion ?: "17.5"} Mobile/15E148 Safari/604.1",
                    platform = "iPhone",
                    osSummary = "iOS 17.5",
                    touchPoints = 5,
                    isDesktop = false,
                )
                isFirefox -> profile.copy(
                    userAgent = "Mozilla/5.0 (Android 14; Mobile; rv:${firefoxVersion ?: "128.0"}) " +
                        "Gecko/${firefoxVersion ?: "128.0"} Firefox/${firefoxVersion ?: "128.0"}",
                    platform = "Linux armv8l",
                    osSummary = "Android 14",
                    touchPoints = 5,
                    isDesktop = false,
                )
                else -> profile.copy(
                    userAgent = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) " +
                        "Chrome/${chromeVersion ?: "131.0.0.0"} Mobile Safari/537.36",
                    platform = "Linux armv8l",
                    osSummary = "Android 10",
                    touchPoints = 5,
                    isDesktop = false,
                )
            }
        }
    }

    fun buildInjectionScript(profile: BrowserProfile): String {
        val cleanUa = sanitizeUserAgent(profile.userAgent)
        val isChromium = isChromiumProfile(cleanUa, profile.browserSummary)
        val isEdge = cleanUa.contains("Edg/", ignoreCase = true) || profile.browserSummary.contains("Edge", ignoreCase = true)
        val safeCores = normalizeHardwareConcurrency(profile.hardwareConcurrency)
        val safeMemoryGb = normalizeDeviceMemoryGb(profile.deviceMemoryGb)
        val primaryLang = profile.language.ifBlank { "en-US" }
        val baseLang = primaryLang.substringBefore("-")
        val langArray = if (baseLang != primaryLang) {
            "[${jsString(primaryLang)}, ${jsString(baseLang)}]"
        } else {
            "[${jsString(primaryLang)}]"
        }
        val dntValue = if (profile.doNotTrack) "\"1\"" else "null"
        val vendor = when {
            profile.browserSummary.contains("Safari", ignoreCase = true) && !isChromium -> "Apple Computer, Inc."
            profile.browserSummary.contains("Firefox", ignoreCase = true) -> ""
            else -> "Google Inc."
        }
        val chPlatform = resolveClientHintsPlatform(profile)
        val chPlatformVersion = resolvePlatformVersion(profile)
        val chFullVersion = extractChromeFullVersion(cleanUa)
        val chMajorVersion = extractChromeMajorVersion(cleanUa)
        val chArch = if (chPlatform == "Android") "arm" else if (profile.platform.contains("Mac", ignoreCase = true)) "arm" else "x86"
        val chBitness = "64"
        val chModel = if (chPlatform == "Android") {
            Regex("""Android [^;)]+;\s*([^)]+)\)""").find(cleanUa)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        } else {
            ""
        }
        val chBrandName = if (isEdge) "Microsoft Edge" else "Google Chrome"
        val chBrandsJs = """
            [
                { brand: "Not(A:Brand", version: "99" },
                { brand: ${jsString(chBrandName)}, version: ${jsString(chMajorVersion)} },
                { brand: "Chromium", version: ${jsString(chMajorVersion)} }
            ]
        """.trimIndent()
        val chFullVersionsJs = """
            [
                { brand: "Not(A:Brand", version: "99.0.0.0" },
                { brand: ${jsString(chBrandName)}, version: ${jsString(chFullVersion)} },
                { brand: "Chromium", version: ${jsString(chFullVersion)} }
            ]
        """.trimIndent()

        val chromeRuntimeBlock = if (isChromium) {
            """
                // Realistic window.chrome object (prevents Android WebView "no-chrome" automation flag)
                try {
                    const existingChrome = (window.chrome && typeof window.chrome === 'object') ? window.chrome : {};
                    const appObj = existingChrome.app || {
                        isInstalled: false,
                        InstallState: { DISABLED: 'disabled', INSTALLED: 'installed', NOT_INSTALLED: 'not_installed' },
                        RunningState: { CANNOT_RUN: 'cannot_run', READY_TO_RUN: 'ready_to_run', RUNNING: 'running' },
                        getDetails: maskNative(function getDetails() { return null; }, 'getDetails'),
                        getIsInstalled: maskNative(function getIsInstalled() { return false; }, 'getIsInstalled'),
                        runningState: maskNative(function runningState() { return 'cannot_run'; }, 'runningState')
                    };
                    const loadTimesFn = existingChrome.loadTimes || maskNative(function loadTimes() {
                        const now = Date.now() / 1000;
                        const navStart = (performance && performance.timing && performance.timing.navigationStart)
                            ? performance.timing.navigationStart / 1000 : now;
                        return {
                            commitLoadTime: navStart,
                            connectionInfo: 'h2',
                            finishDocumentLoadTime: now,
                            finishLoadTime: now,
                            firstPaintAfterLoadTime: 0,
                            firstPaintTime: navStart + 0.12,
                            navigationType: 'Other',
                            npnNegotiatedProtocol: 'h2',
                            requestTime: navStart,
                            startLoadTime: navStart,
                            wasAlternateProtocolAvailable: false,
                            wasFetchedViaSpdy: true,
                            wasNpnNegotiated: true
                        };
                    }, 'loadTimes');
                    const csiFn = existingChrome.csi || maskNative(function csi() {
                        const navStart = (performance && performance.timing && performance.timing.navigationStart)
                            ? performance.timing.navigationStart : Date.now();
                        return {
                            onloadT: Date.now(),
                            pageT: Math.max(1, Date.now() - navStart),
                            startE: navStart,
                            tran: 15
                        };
                    }, 'csi');
                    const runtimeObj = existingChrome.runtime || {
                        OnInstalledReason: { CHROME_UPDATE: 'chrome_update', INSTALL: 'install', SHARED_MODULE_UPDATE: 'shared_module_update', UPDATE: 'update' },
                        OnRestartRequiredReason: { APP_UPDATE: 'app_update', OS_UPDATE: 'os_update', PERIODIC: 'periodic' },
                        PlatformArch: { ARM: 'arm', ARM64: 'arm64', MIPS: 'mips', MIPS64: 'mips64', X86_32: 'x86-32', X86_64: 'x86-64' },
                        PlatformNaclArch: { ARM: 'arm', MIPS: 'mips', MIPS64: 'mips64', X86_32: 'x86-32', X86_64: 'x86-64' },
                        PlatformOs: { ANDROID: 'android', CROS: 'cros', LINUX: 'linux', MAC: 'mac', OPENBSD: 'openbsd', WIN: 'win' },
                        RequestUpdateCheckStatus: { NO_UPDATE: 'no_update', THROTTLED: 'throttled', UPDATE_AVAILABLE: 'update_available' },
                        connect: maskNative(function connect() { throw new TypeError('Error in invocation of runtime.connect(): No extension id.'); }, 'connect'),
                        sendMessage: maskNative(function sendMessage() { throw new TypeError('Error in invocation of runtime.sendMessage(): No extension id.'); }, 'sendMessage'),
                        id: undefined
                    };
                    const chromeObj = Object.assign({}, existingChrome, {
                        app: appObj,
                        csi: csiFn,
                        loadTimes: loadTimesFn,
                        runtime: runtimeObj
                    });
                    Object.defineProperty(window, 'chrome', {
                        value: chromeObj,
                        writable: false,
                        enumerable: true,
                        configurable: true
                    });
                } catch(e) {}

                // Client Hints alignment (navigator.userAgentData)
                try {
                    const brands = $chBrandsJs;
                    const fullVersionList = $chFullVersionsJs;
                    const uaDataObj = {
                        brands: brands,
                        mobile: ${!profile.isDesktop},
                        platform: ${jsString(chPlatform)},
                        getHighEntropyValues: maskNative(function getHighEntropyValues(hints) {
                            const out = {
                                brands: brands,
                                mobile: ${!profile.isDesktop},
                                platform: ${jsString(chPlatform)}
                            };
                            if (Array.isArray(hints)) {
                                if (hints.includes('architecture')) out.architecture = ${jsString(chArch)};
                                if (hints.includes('bitness')) out.bitness = ${jsString(chBitness)};
                                if (hints.includes('model')) out.model = ${jsString(chModel)};
                                if (hints.includes('platformVersion')) out.platformVersion = ${jsString(chPlatformVersion)};
                                if (hints.includes('uaFullVersion')) out.uaFullVersion = ${jsString(chFullVersion)};
                                if (hints.includes('fullVersionList')) out.fullVersionList = fullVersionList;
                                if (hints.includes('wow64')) out.wow64 = false;
                                if (hints.includes('formFactors')) out.formFactors = [${jsString(if (profile.isDesktop) "Desktop" else "Mobile")}];
                            }
                            return Promise.resolve(out);
                        }, 'getHighEntropyValues'),
                        toJSON: maskNative(function toJSON() {
                            return {
                                brands: brands,
                                mobile: ${!profile.isDesktop},
                                platform: ${jsString(chPlatform)}
                            };
                        }, 'toJSON')
                    };
                    defineProp(Navigator.prototype, 'userAgentData', () => uaDataObj);
                } catch(e) {}
            """.trimIndent()
        } else {
            """
                // Non-Chromium profile (Safari / Firefox): ensure window.chrome & userAgentData are absent
                try {
                    if ('chrome' in window) {
                        Object.defineProperty(window, 'chrome', { get: () => undefined, configurable: true, enumerable: false });
                    }
                } catch(e) {}
                try {
                    Object.defineProperty(Navigator.prototype, 'userAgentData', { get: () => undefined, configurable: true, enumerable: false });
                } catch(e) {}
            """.trimIndent()
        }

        val deviceMemoryBlock = if (isChromium) {
            // W3C Device Memory spec: Chromium strictly caps & buckets deviceMemory to {0.25, 0.5, 1, 2, 4, 8}
            "defineProp(Navigator.prototype, 'deviceMemory', () => $safeMemoryGb);"
        } else {
            // Neither Safari nor Firefox implements navigator.deviceMemory
            "try { Object.defineProperty(Navigator.prototype, 'deviceMemory', { get: maskNative(() => undefined, 'get deviceMemory'), configurable: true, enumerable: false }); } catch(e) {}"
        }

        val webRtcBlock = when (profile.webRtcMode) {
            WebRtcMode.DISABLED -> """
                try {
                    const blockRtc = function() {
                        console.info('[XR-WEBRTC-BLOCKED] Blocked RTCPeerConnection attempt');
                        throw new Error('WebRTC disabled by XR Browser privacy shield');
                    };
                    Object.defineProperty(window, 'RTCPeerConnection', { get: () => { console.info('[XR-WEBRTC-BLOCKED] RTCPeerConnection hidden'); return undefined; }, configurable: true });
                    Object.defineProperty(window, 'webkitRTCPeerConnection', { get: () => undefined, configurable: true });
                    Object.defineProperty(window, 'mozRTCPeerConnection', { get: () => undefined, configurable: true });
                    if (navigator.mediaDevices && navigator.mediaDevices.getUserMedia) {
                        navigator.mediaDevices.getUserMedia = () => Promise.reject(new DOMException('Permission denied', 'NotAllowedError'));
                    }
                } catch(e) {}
            """.trimIndent()

            WebRtcMode.PROXY_ONLY -> """
                try {
                    const OrigPC = window.RTCPeerConnection || window.webkitRTCPeerConnection;
                    if (OrigPC) {
                        const PatchedPC = function(config, constraints) {
                            console.info('[XR-WEBRTC-RELAY] Enforced iceTransportPolicy=relay');
                            const safeConfig = Object.assign({}, config || {}, { iceTransportPolicy: 'relay' });
                            return new OrigPC(safeConfig, constraints);
                        };
                        PatchedPC.prototype = OrigPC.prototype;
                        window.RTCPeerConnection = PatchedPC;
                        if (window.webkitRTCPeerConnection) window.webkitRTCPeerConnection = PatchedPC;
                    }
                } catch(e) {}
            """.trimIndent()

            WebRtcMode.STANDARD -> """
                try {
                    const OrigPC = window.RTCPeerConnection || window.webkitRTCPeerConnection;
                    if (OrigPC) {
                        const WrappedPC = function(config, constraints) {
                            console.warn('[XR-LEAK-WEBRTC] Page opened RTCPeerConnection in Standard mode — real IP may leak');
                            return new OrigPC(config, constraints);
                        };
                        WrappedPC.prototype = OrigPC.prototype;
                        window.RTCPeerConnection = WrappedPC;
                        if (window.webkitRTCPeerConnection) window.webkitRTCPeerConnection = WrappedPC;
                    }
                } catch(e) {}
            """.trimIndent()
        }

        val canvasNoiseBlock = if (profile.canvasNoiseEnabled) {
            """
                try {
                    const cSeed = ${profile.canvasNoiseSeed % 997};
                    const applyNoise = (data, w, h) => {
                        if (!data || !data.length || !w || !h || w <= 0 || h <= 0) return;
                        const step = Math.max(4, Math.floor((w * h) / 64) * 4);
                        for (let i = 0; i < data.length; i += step) {
                            const delta = ((i + cSeed) % 3) - 1;
                            data[i] = Math.max(0, Math.min(255, data[i] + delta));
                        }
                    };
                    const origGetImageData = CanvasRenderingContext2D.prototype.getImageData;
                    CanvasRenderingContext2D.prototype.getImageData = function(sx, sy, sw, sh) {
                        const imageData = origGetImageData.call(this, sx, sy, sw, sh);
                        try { applyNoise(imageData.data, sw, sh); } catch(e) {}
                        return imageData;
                    };
                    const origToDataURL = HTMLCanvasElement.prototype.toDataURL;
                    HTMLCanvasElement.prototype.toDataURL = function() {
                        try {
                            const ctx = this.getContext('2d');
                            if (ctx && this.width > 0 && this.height > 0 && this.width <= 1024 && this.height <= 1024) {
                                const img = origGetImageData.call(ctx, 0, 0, 1, 1);
                                img.data[0] = (img.data[0] + (cSeed % 5)) & 255;
                                ctx.putImageData(img, 0, 0);
                            }
                        } catch(e) {}
                        return origToDataURL.apply(this, arguments);
                    };
                } catch(e) {}
            """.trimIndent()
        } else ""

        val audioNoiseBlock = if (profile.audioNoiseEnabled) {
            """
                try {
                    const aSeed = ${profile.audioNoiseSeed % 1000} * 1e-7;
                    if (window.AudioBuffer && AudioBuffer.prototype.getChannelData) {
                        const origGetChannelData = AudioBuffer.prototype.getChannelData;
                        AudioBuffer.prototype.getChannelData = function() {
                            const data = origGetChannelData.apply(this, arguments);
                            for (let i = 0; i < data.length; i += 100) {
                                data[i] = data[i] + aSeed * (((i + 7) % 3) - 1);
                            }
                            return data;
                        };
                    }
                } catch(e) {}
            """.trimIndent()
        } else ""

        return """
            (function() {
                if (window.__veilInjected === ${profile.id} && window.__veilSeed === ${profile.canvasNoiseSeed}) return;
                window.__veilInjected = ${profile.id};
                window.__veilSeed = ${profile.canvasNoiseSeed};
                window.__veilMeta = {
                    profileName: ${jsString(profile.name)},
                    deviceName: ${jsString(profile.deviceName)},
                    realismScore: ${profile.realismScore},
                    canvasNoise: ${profile.canvasNoiseEnabled},
                    audioNoise: ${profile.audioNoiseEnabled},
                    webRtcMode: ${jsString(profile.webRtcMode.label)},
                    canvasHashSeed: ${jsString(profile.shortCanvasHash)}
                };

                const nativeStringMap = new WeakMap();
                const origFnToString = Function.prototype.toString;
                const maskNative = (fn, name) => {
                    try {
                        nativeStringMap.set(fn, 'function ' + (name || fn.name || '') + '() { [native code] }');
                    } catch(e) {}
                    return fn;
                };
                try {
                    const wrappedToString = function toString() {
                        if (nativeStringMap.has(this)) return nativeStringMap.get(this);
                        return origFnToString.call(this);
                    };
                    nativeStringMap.set(wrappedToString, 'function toString() { [native code] }');
                    Object.defineProperty(Function.prototype, 'toString', {
                        value: wrappedToString,
                        writable: true,
                        configurable: true,
                        enumerable: false
                    });
                } catch(e) {}

                const defineProp = (obj, prop, getter) => {
                    try {
                        const wrappedGetter = maskNative(getter, 'get ' + prop);
                        Object.defineProperty(obj, prop, { get: wrappedGetter, configurable: true, enumerable: true });
                    } catch(e) {}
                };

                // Navigator spoofing (W3C-valid hardware ranges + browser consistency)
                defineProp(Navigator.prototype, 'userAgent', () => ${jsString(cleanUa)});
                defineProp(Navigator.prototype, 'appVersion', () => ${jsString(cleanUa.removePrefix("Mozilla/"))});
                defineProp(Navigator.prototype, 'platform', () => ${jsString(profile.platform)});
                defineProp(Navigator.prototype, 'vendor', () => ${jsString(vendor)});
                defineProp(Navigator.prototype, 'hardwareConcurrency', () => $safeCores);
                $deviceMemoryBlock
                defineProp(Navigator.prototype, 'maxTouchPoints', () => ${profile.touchPoints});
                defineProp(Navigator.prototype, 'language', () => ${jsString(primaryLang)});
                defineProp(Navigator.prototype, 'languages', () => Object.freeze($langArray));
                defineProp(Navigator.prototype, 'doNotTrack', () => $dntValue);
                defineProp(Navigator.prototype, 'webdriver', () => false);
                defineProp(Navigator.prototype, 'pdfViewerEnabled', () => ${profile.isDesktop});

                // Strip common automation globals if present
                try {
                    for (const k of Object.keys(window)) {
                        if (k.startsWith('cdc_') || k.startsWith('${'$'}cdc_')) {
                            try { delete window[k]; } catch(e) {}
                        }
                    }
                } catch(e) {}

                $chromeRuntimeBlock

                // Screen & DPR spoofing
                // A mobile profile must never report a screen larger than the real window.
                // Sites such as m.facebook.com size the page from screen.availHeight (minus the
                // iOS toolbar, 44px) and lock scrolling while a dialog is open, so an oversized
                // spoofed height pushes the dialog's bottom buttons out of reach.
                const xrClampScreen = ${!profile.isDesktop};
                const xrSpoofW = ${profile.screenWidth};
                const xrSpoofH = ${profile.screenHeight};
                const xrChromeGap = ${if (profile.isDesktop) 40 else 48};
                const xrRealDpr = (typeof window.devicePixelRatio === 'number' && window.devicePixelRatio > 0) ? window.devicePixelRatio : 1;
                let xrRealScreenW = 0;
                let xrRealScreenH = 0;
                try { xrRealScreenW = Math.round(screen.width) || 0; xrRealScreenH = Math.round(screen.height) || 0; } catch(e) {}
                let xrMaxViewH = 0;
                try { window.addEventListener('orientationchange', () => { xrMaxViewH = 0; }); } catch(e) {}
                const xrViewHeight = () => {
                    // outerHeight is the WebView's own height and does not depend on the page's
                    // viewport meta tag. Older WebViews report it in physical pixels.
                    let h = 0;
                    try {
                        const oh = window.outerHeight || 0;
                        if (oh > 0) {
                            h = (xrRealScreenH > 0 && oh > xrRealScreenH * 1.05) ? Math.round(oh / xrRealDpr) : Math.round(oh);
                            if (xrRealScreenH > 0) h = Math.min(h, xrRealScreenH);
                            if (h > xrMaxViewH) xrMaxViewH = h;
                        }
                    } catch(e) {}
                    if (xrMaxViewH > 0) return xrMaxViewH;
                    // No outerHeight yet: fall back to the layout viewport, never above the real screen.
                    try {
                        const ih = Math.round(window.innerHeight || 0);
                        if (ih > 0) h = xrRealScreenH > 0 ? Math.min(ih, xrRealScreenH) : ih;
                    } catch(e) {}
                    return h;
                };
                const xrScreenWidth = () => (xrClampScreen && xrRealScreenW > 0) ? Math.min(xrSpoofW, xrRealScreenW) : xrSpoofW;
                const xrScreenHeight = () => {
                    if (!xrClampScreen) return xrSpoofH;
                    const viewH = xrViewHeight();
                    // availHeight = height - gap, and the page may subtract a 44px toolbar from it.
                    if (viewH > 0) return Math.min(xrSpoofH, viewH + xrChromeGap + 44);
                    return xrRealScreenH > 0 ? Math.min(xrSpoofH, xrRealScreenH) : xrSpoofH;
                };
                defineProp(Screen.prototype, 'width', () => xrScreenWidth());
                defineProp(Screen.prototype, 'height', () => xrScreenHeight());
                defineProp(Screen.prototype, 'availWidth', () => xrScreenWidth());
                defineProp(Screen.prototype, 'availHeight', () => Math.max(300, xrScreenHeight() - xrChromeGap));
                defineProp(Screen.prototype, 'colorDepth', () => 24);
                defineProp(Screen.prototype, 'pixelDepth', () => 24);
                defineProp(window, 'devicePixelRatio', () => ${profile.devicePixelRatio});

                // WebGL Vendor & Renderer spoofing
                const patchWebGL = (ctx) => {
                    if (!ctx || !ctx.prototype || !ctx.prototype.getParameter) return;
                    const orig = ctx.prototype.getParameter;
                    ctx.prototype.getParameter = maskNative(function getParameter(param) {
                        if (param === 37445) return ${jsString(profile.webglVendor)};
                        if (param === 37446) return ${jsString(profile.webglRenderer)};
                        return orig.call(this, param);
                    }, 'getParameter');
                };
                try { patchWebGL(window.WebGLRenderingContext); } catch(e) {}
                try { patchWebGL(window.WebGL2RenderingContext); } catch(e) {}

                // Timezone spoofing
                try {
                    const origResolved = Intl.DateTimeFormat.prototype.resolvedOptions;
                    Intl.DateTimeFormat.prototype.resolvedOptions = maskNative(function resolvedOptions() {
                        const res = origResolved.call(this);
                        res.timeZone = ${jsString(profile.timezone)};
                        return res;
                    }, 'resolvedOptions');
                } catch(e) {}

                $canvasNoiseBlock
                $audioNoiseBlock
                $webRtcBlock
            })();
        """.trimIndent()
    }

    fun buildFingerprintLabHtml(profile: BrowserProfile, proxy: ProxyConfig?): String {
        val proxyBadge = if (proxy != null) {
            "${proxy.type.label} • ${proxy.host}:${proxy.port}"
        } else {
            "Direct Connection"
        }
        val proxyColor = if (proxy != null) "#2EE59D" else "#FFB547"
        val escapedName = escapeHtml(profile.name)
        val escapedDevice = escapeHtml(profile.deviceName)
        val escapedProxy = escapeHtml(proxyBadge)
        val script = buildInjectionScript(profile)

        return """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0" />
<title>XR Browser Fingerprint Lab</title>
<style>
  :root {
    --bg: #0B0E14;
    --surface: #141B27;
    --card: #182030;
    --border: #253248;
    --mint: #2EE59D;
    --cyan: #45B7FF;
    --amber: #FFB547;
    --text: #EDF2F9;
    --muted: #99A7BD;
  }
  * { box-sizing: border-box; margin: 0; padding: 0; }
  body {
    font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
    background: radial-gradient(circle at top right, rgba(46,229,157,0.08), transparent 45%),
                radial-gradient(circle at top left, rgba(69,183,255,0.07), transparent 40%),
                var(--bg);
    color: var(--text);
    padding: 16px;
    line-height: 1.45;
  }
  .hero {
    background: linear-gradient(135deg, #142230 0%, #101723 100%);
    border: 1px solid #263B4D;
    border-radius: 18px;
    padding: 18px;
    margin-bottom: 14px;
  }
  .badge-row {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
    margin-bottom: 10px;
  }
  .pill {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    font-size: 11px;
    font-weight: 600;
    padding: 4px 10px;
    border-radius: 999px;
    background: rgba(46,229,157,0.14);
    color: var(--mint);
    letter-spacing: 0.3px;
  }
  .pill-proxy {
    background: rgba(255,181,71,0.12);
    color: $proxyColor;
  }
  h1 { font-size: 21px; font-weight: 700; letter-spacing: -0.3px; margin-bottom: 4px; }
  .sub { font-size: 13px; color: var(--muted); }
  .score-bar {
    margin-top: 14px;
    display: flex;
    justify-content: space-between;
    align-items: center;
    background: rgba(11,14,20,0.6);
    border: 1px solid var(--border);
    border-radius: 12px;
    padding: 10px 14px;
  }
  .score-val { font-size: 22px; font-weight: 700; color: var(--mint); font-family: ui-monospace, monospace; }
  .section-title {
    font-size: 11px;
    text-transform: uppercase;
    letter-spacing: 1px;
    color: var(--cyan);
    font-weight: 700;
    margin: 14px 2px 8px;
  }
  .grid { display: grid; grid-template-columns: 1fr; gap: 8px; }
  .row-card {
    background: var(--card);
    border: 1px solid var(--border);
    border-radius: 12px;
    padding: 11px 13px;
  }
  .label { font-size: 11px; color: var(--muted); margin-bottom: 3px; display: flex; justify-content: space-between; }
  .status-ok { color: var(--mint); font-weight: 600; font-size: 10px; text-transform: uppercase; }
  .val {
    font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
    font-size: 12px;
    color: var(--text);
    word-break: break-word;
  }
  .links {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 8px;
    margin-top: 8px;
  }
  .link-btn {
    display: block;
    text-decoration: none;
    color: var(--text);
    background: var(--surface);
    border: 1px solid var(--border);
    border-radius: 12px;
    padding: 11px 12px;
    font-size: 12px;
    font-weight: 600;
  }
  .link-btn span { display: block; color: var(--muted); font-size: 10px; font-weight: 400; margin-top: 2px; }
</style>
<script>$script</script>
</head>
<body>
  <div class="hero">
    <div class="badge-row">
      <div class="pill">● SHIELD ACTIVE</div>
      <div class="pill pill-proxy">$escapedProxy</div>
    </div>
    <h1>$escapedName</h1>
    <div class="sub">Emulating $escapedDevice • Live runtime audit</div>
    <div class="score-bar">
      <div>
        <div style="font-size:12px;font-weight:600;">Stealth Realism Score</div>
        <div style="font-size:11px;color:var(--muted);" id="rtc-summary">Checking WebRTC &amp; webdriver...</div>
      </div>
      <div class="score-val">${profile.realismScore}%</div>
    </div>
  </div>

  <div class="section-title">Live Spoofed Identity</div>
  <div class="grid" id="probe-grid"></div>

  <div class="section-title">Verify On External Testers</div>
  <div class="links">
    <a class="link-btn" href="https://browserleaks.com/ip">BrowserLeaks IP<span>Check proxy exit IP</span></a>
    <a class="link-btn" href="https://pixelscan.net">PixelScan<span>Consistency check</span></a>
    <a class="link-btn" href="https://amiunique.org/fingerprint">AmIUnique<span>Entropy analysis</span></a>
    <a class="link-btn" href="https://duckduckgo.com">DuckDuckGo<span>Private search</span></a>
  </div>

<script>
  function hashStr(str) {
    let h = 2166136261;
    for (let i = 0; i < str.length; i++) {
      h ^= str.charCodeAt(i);
      h = Math.imul(h, 16777619);
    }
    return (h >>> 0).toString(16).toUpperCase().padStart(8, '0');
  }

  function readWebGL() {
    try {
      const c = document.createElement('canvas');
      const gl = c.getContext('webgl', { failIfMajorPerformanceCaveat: false }) || c.getContext('experimental-webgl');
      if (!gl) return 'Unavailable';
      const out = gl.getParameter(37445) + ' — ' + gl.getParameter(37446);
      const ext = gl.getExtension('WEBGL_lose_context');
      if (ext) ext.loseContext();
      return out;
    } catch (e) { return 'Error'; }
  }

  function readCanvasHash() {
    try {
      const c = document.createElement('canvas');
      c.width = 240; c.height = 48;
      const ctx = c.getContext('2d');
      ctx.fillStyle = '#0B0E14';
      ctx.fillRect(0, 0, 240, 48);
      ctx.font = '15px sans-serif';
      ctx.fillStyle = '#2EE59D';
      ctx.fillText('XRBrowser_' + navigator.platform, 8, 28);
      return hashStr(c.toDataURL());
    } catch (e) { return 'Blocked'; }
  }

  const tz = (() => {
    try { return Intl.DateTimeFormat().resolvedOptions().timeZone; } catch(e) { return 'N/A'; }
  })();
  const rtcState = (typeof window.RTCPeerConnection === 'undefined') ? 'Blocked (Protected)' : 'Active / Filtered';

  document.getElementById('rtc-summary').textContent =
    'webdriver: ' + navigator.webdriver + ' • WebRTC: ' + rtcState;

  const memText = (typeof navigator.deviceMemory === 'number')
    ? navigator.deviceMemory + ' GB RAM (W3C capped)'
    : 'Hidden (Safari/Firefox)';
  const chromeObjState = (typeof window.chrome === 'object' && window.chrome !== null)
    ? 'Present (runtime + csi + loadTimes)'
    : 'Absent (expected for non-Chrome)';

  const probes = [
    ['User Agent', navigator.userAgent, 'Spoofed'],
    ['Platform & Touch', navigator.platform + ' • ' + navigator.maxTouchPoints + ' touch pts', 'Matched'],
    ['CPU & Memory', navigator.hardwareConcurrency + ' cores • ' + memText, 'Valid'],
    ['Chrome Object', chromeObjState, (typeof window.chrome === 'object' && window.chrome !== null) ? 'Ready' : 'Hidden'],
    ['Screen & DPR', screen.width + '×' + screen.height + ' @' + window.devicePixelRatio + 'x (24-bit)', 'Spoofed'],
    ['WebGL GPU', readWebGL(), 'Spoofed'],
    ['Canvas 2D Hash', readCanvasHash() + ' (seed ' + (window.__veilMeta?.canvasHashSeed || '') + ')', ${if (profile.canvasNoiseEnabled) "'Noised'" else "'Clean'"}],
    ['Timezone & Locale', tz + ' • ' + (navigator.languages || [navigator.language]).join(', '), 'Matched'],
    ['WebRTC Policy', rtcState, '${profile.webRtcMode.label}'],
    ['Automation Flag', 'navigator.webdriver = ' + String(navigator.webdriver), navigator.webdriver ? 'Alert' : 'Hidden']
  ];

  const grid = document.getElementById('probe-grid');
  probes.forEach(([label, val, status]) => {
    const card = document.createElement('div');
    card.className = 'row-card';
    card.innerHTML = '<div class="label"><span>' + label + '</span><span class="status-ok">' + status + '</span></div>'
      + '<div class="val"></div>';
    card.querySelector('.val').textContent = val;
    grid.appendChild(card);
  });
</script>
</body>
</html>
        """.trimIndent()
    }

    private fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
