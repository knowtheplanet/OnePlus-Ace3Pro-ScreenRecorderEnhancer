package io.github.nanguage.audiocaptureunlock;

import android.app.Application;
import android.content.ContentResolver;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.RectF;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.media.MediaCrypto;
import android.media.MediaFormat;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Surface;
import android.view.WindowManager;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class MainHook implements IXposedHookLoadPackage {

    private static final String TAG = "[HookXitong]";
    private static final String MODULE_PACKAGE = "io.github.nanguage.audiocaptureunlock";
    private static final String TARGET_PACKAGE = "com.oplus.screenrecorder";
    private static final String BITRATE_MODE_KEY = "hookxitong_record_bitrate_mode";

    private static final int TARGET_RESOLUTION_LEVEL = 3;
    private static final int[] BITRATE_MBPS_OPTIONS = {16, 20, 24, 30, 50};
    private static final int MODE_AUTO = 0;
    private static final int MODE_CBR = 1;
    private static final int MODE_VBR = 2;
    private static final int DEFAULT_BITRATE_INDEX = 2;
    private static final int DEFAULT_BITRATE_MODE = MODE_AUTO;
    private static final int NON_2K_NATIVE_RESOLUTION_INDEX = 3;
    private static final int TWO_K_NATIVE_RESOLUTION_INDEX = 2;

    private static final Set<String> sLoggedKeys = new LinkedHashSet<>();
    private static volatile boolean sResourceHooksInstalled;
    private static volatile Context sAppContext;
    private static volatile Boolean sIsTwoKScreen;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (MODULE_PACKAGE.equals(lpparam.packageName)) {
            return;
        }

        if (!TARGET_PACKAGE.equals(lpparam.packageName)) {
            return;
        }

        try {
            hookScreenRecorder(lpparam.classLoader);
            XposedBridge.log(TAG + " hooked " + lpparam.packageName + " / " + lpparam.processName);
        } catch (Throwable t) {
            XposedBridge.log(TAG + " failed in " + lpparam.packageName + ": " + t.getMessage());
        }
    }

    private void hookScreenRecorder(ClassLoader cl) {
        hookResourceArrays(cl);
        hookResolutionSupportGate(cl);
        hookSelectedResolution(cl);
        hookAvComponentResolution(cl);
        hookRecorderSettings(cl);
        hookVideoConfig(cl);
        hookFinalVideoFormat(cl);
        hookMediaCodecConfigure();
    }

    private void hookResourceArrays(ClassLoader cl) {
        try {
            XposedHelpers.findAndHookMethod(
                Application.class,
                "attach",
                Context.class,
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        Context context = (Context) param.args[0];
                        if (context == null || !TARGET_PACKAGE.equals(context.getPackageName())) {
                            return;
                        }
                        installArrayHooks(context, cl);
                    }
                }
            );
        } catch (Throwable t) {
            XposedBridge.log(TAG + " skip Application.attach: " + t.getMessage());
        }
    }

    private void installArrayHooks(Context context, ClassLoader cl) {
        if (sResourceHooksInstalled) {
            return;
        }
        synchronized (MainHook.class) {
            if (sResourceHooksInstalled) {
                return;
            }
            try {
                Context appContext = context.getApplicationContext() != null ? context.getApplicationContext() : context;
                sAppContext = appContext;
                sIsTwoKScreen = Boolean.valueOf(isTwoKScreen(cl, appContext));

                final int bitRateArrayId = context.getResources().getIdentifier("video_bit_rate_array_num", "array", TARGET_PACKAGE);
                final int bitRateTextArrayId = context.getResources().getIdentifier("video_bit_rate_array", "array", TARGET_PACKAGE);
                final int fileSizeArrayId = context.getResources().getIdentifier("video_file_size_array", "array", TARGET_PACKAGE);
                final int resolutionArrayId = context.getResources().getIdentifier("video_resolution_array", "array", TARGET_PACKAGE);

                XposedHelpers.findAndHookMethod(
                    Resources.class,
                    "getStringArray",
                    int.class,
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            int id = (int) param.args[0];
                            String[] original = (String[]) param.getResult();
                            if (original == null) {
                                return;
                            }
                            if (id == bitRateArrayId) {
                                param.setResult(buildBitrateNumberArray());
                                logOnce("bitrate_array", "bitrate array -> " + Arrays.toString((String[]) param.getResult()));
                            } else if (id == bitRateTextArrayId) {
                                param.setResult(buildBitrateLabelArray());
                                logOnce("bitrate_text_array", "bitrate text array -> " + Arrays.toString((String[]) param.getResult()));
                            } else if (id == fileSizeArrayId) {
                                param.setResult(buildBitrateSizeArray());
                                logOnce("file_size_array", "file size array -> " + Arrays.toString((String[]) param.getResult()));
                            } else if (id == resolutionArrayId) {
                                param.setResult(insertBeforeLast(original, formatNativeResolutionLabel(appContext)));
                                logOnce("resolution_array", "expanded resolution array to " + Arrays.toString((String[]) param.getResult()));
                            }
                        }
                    }
                );
                sResourceHooksInstalled = true;
                XposedBridge.log(TAG + " installed array hooks");
            } catch (Throwable t) {
                XposedBridge.log(TAG + " installArrayHooks failed: " + t.getMessage());
            }
        }
    }

    private String[] insertBeforeLast(String[] original, String value) {
        if (original.length == 0 || contains(original, value)) {
            return original;
        }
        String[] extended = new String[original.length + 1];
        int insertAt = Math.max(0, original.length - 1);
        System.arraycopy(original, 0, extended, 0, insertAt);
        extended[insertAt] = value;
        System.arraycopy(original, insertAt, extended, insertAt + 1, original.length - insertAt);
        return extended;
    }

    private String[] buildBitrateNumberArray() {
        String[] result = new String[BITRATE_MBPS_OPTIONS.length];
        for (int i9 = 0; i9 < BITRATE_MBPS_OPTIONS.length; i9++) {
            result[i9] = String.valueOf(BITRATE_MBPS_OPTIONS[i9]);
        }
        return result;
    }

    private String[] buildBitrateLabelArray() {
        String[] result = new String[BITRATE_MBPS_OPTIONS.length];
        for (int i9 = 0; i9 < BITRATE_MBPS_OPTIONS.length; i9++) {
            result[i9] = BITRATE_MBPS_OPTIONS[i9] + " Mbps";
        }
        return result;
    }

    private String[] buildBitrateSizeArray() {
        return new String[] {
            "600 MB",
            "750 MB",
            "900 MB",
            "1.1 GB",
            "1.9 GB"
        };
    }

    private boolean contains(String[] array, String value) {
        for (String item : array) {
            if (value.equals(item)) {
                return true;
            }
        }
        return false;
    }

    private String formatNativeResolutionLabel(Context context) {
        int[] size = resolveRecordSize(context);
        return size[0] + "x" + size[1];
    }

    private void hookResolutionSupportGate(ClassLoader cl) {
        try {
            XposedHelpers.findAndHookMethod(
                "c4.c",
                cl,
                "a",
                int.class,
                int.class,
                int.class,
                boolean.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        int width = (int) param.args[0];
                        int height = (int) param.args[1];
                        if (width > 0 && height > 0 && width <= 4096 && height <= 4096) {
                            param.setResult(true);
                            logOnce("resolution_gate", "allow resolution " + width + "x" + height);
                        }
                    }
                }
            );
        } catch (Throwable t) {
            XposedBridge.log(TAG + " skip c4.c.a: " + t.getMessage());
        }
    }

    private void hookSelectedResolution(ClassLoader cl) {
        try {
            XposedHelpers.findAndHookMethod(
                "com.oplus.screenrecorder.setting.l0",
                cl,
                "e",
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        Object forced = buildForcedResolutionTuple(cl, getContextFromL0(param.thisObject));
                        if (forced != null) {
                            param.setResult(forced);
                        }
                    }
                }
            );
            XposedBridge.log(TAG + " hooked l0.e selected resolution");
        } catch (Throwable t) {
            XposedBridge.log(TAG + " skip l0.e: " + t.getMessage());
        }
    }

    private void hookAvComponentResolution(ClassLoader cl) {
        hookStaticContextTuple(cl, "q3.b", "b");
        hookStaticContextTuple(cl, "q3.b", "d");
    }

    private void hookStaticContextTuple(ClassLoader cl, String className, String methodName) {
        try {
            XposedHelpers.findAndHookMethod(
                className,
                cl,
                methodName,
                Context.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        Object forced = buildForcedResolutionTuple(cl, (Context) param.args[0]);
                        if (forced != null) {
                            param.setResult(forced);
                        }
                    }
                }
            );
            XposedBridge.log(TAG + " hooked " + className + "." + methodName);
        } catch (Throwable t) {
            XposedBridge.log(TAG + " skip " + className + "." + methodName + ": " + t.getMessage());
        }
    }

    private Context getContextFromL0(Object instance) {
        if (instance == null) {
            return null;
        }
        try {
            Object context = XposedHelpers.getObjectField(instance, "f8156a");
            return context instanceof Context ? (Context) context : null;
        } catch (Throwable t) {
            XposedBridge.log(TAG + " cannot read l0 context: " + t.getMessage());
            return null;
        }
    }

    private Object buildForcedResolutionTuple(ClassLoader cl, Context context) {
        try {
            int[] size = resolveRecordSize(context);
            int bitrate = resolveBitrate(context);
            Class<?> tupleClass = XposedHelpers.findClass("d7.n", cl);
            Object tuple = XposedHelpers.newInstance(
                tupleClass,
                Integer.valueOf(size[0]),
                Integer.valueOf(size[1]),
                Integer.valueOf(bitrate)
            );
            logOnce("forced_tuple", "force selected resolution " + size[0] + "x" + size[1] + " bitrate=" + bitrate);
            return tuple;
        } catch (Throwable t) {
            XposedBridge.log(TAG + " build forced tuple failed: " + t.getMessage());
            return null;
        }
    }

    private int[] resolveRecordSize(Context context) {
        int width = 0;
        int height = 0;

        if (context != null) {
            width = readIntSetting(context, "hookxitong_record_width", 0);
            height = readIntSetting(context, "hookxitong_record_height", 0);
        }

        if (width <= 0 || height <= 0) {
            DisplayMetrics metrics = new DisplayMetrics();
            if (context != null) {
                try {
                    Object service = context.getSystemService(Context.WINDOW_SERVICE);
                    if (service instanceof WindowManager) {
                        ((WindowManager) service).getDefaultDisplay().getRealMetrics(metrics);
                    }
                } catch (Throwable ignored) {
                }
                if (metrics.widthPixels <= 0 || metrics.heightPixels <= 0) {
                    metrics = context.getResources().getDisplayMetrics();
                }
            }

            width = metrics.widthPixels;
            height = metrics.heightPixels;
        }

        if (width <= 0 || height <= 0) {
            width = 1440;
            height = 3200;
        }

        int shortSide = alignEven(Math.min(width, height));
        int longSide = alignEven(Math.max(width, height));
        return new int[] { shortSide, longSide };
    }

    private int resolveBitrate(Context context) {
        int index = resolveBitrateIndex(context);
        return BITRATE_MBPS_OPTIONS[index] * 1_000_000;
    }

    private int resolveBitrateIndex(Context context) {
        int index = context == null ? DEFAULT_BITRATE_INDEX : readIntSetting(context, "recording_settings_custom_bit_rate_level", DEFAULT_BITRATE_INDEX);
        if (index < 0 || index >= BITRATE_MBPS_OPTIONS.length) {
            index = DEFAULT_BITRATE_INDEX;
        }
        return index;
    }

    private int resolveBitrateMode(Context context) {
        int mode = context == null ? DEFAULT_BITRATE_MODE : readIntSetting(context, BITRATE_MODE_KEY, DEFAULT_BITRATE_MODE);
        if (mode < MODE_AUTO || mode > MODE_VBR) {
            mode = DEFAULT_BITRATE_MODE;
        }
        return mode;
    }

    private int readIntSetting(Context context, String key, int defaultValue) {
        try {
            return Settings.System.getInt(context.getContentResolver(), key, defaultValue);
        } catch (Throwable ignored) {
            return defaultValue;
        }
    }

    private static int alignEven(int value) {
        return (value % 2 == 0) ? value : value + 1;
    }

    private void hookRecorderSettings(ClassLoader cl) {
        hookSettingsInt(cl, "getInt", false);
        hookSettingsInt(cl, "getIntForUser", false);
        hookSettingsInt(cl, "putInt", true);
        hookSettingsInt(cl, "putIntForUser", true);
    }

    private void hookSettingsInt(ClassLoader cl, String methodName, boolean isWrite) {
        try {
            boolean forUser = methodName.endsWith("ForUser");
            if (isWrite) {
                XC_MethodHook writeHook = new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        String key = (String) param.args[1];
                        int original = (int) param.args[2];
                        int forced = forceSettingValue(key, original);
                        if (forced != original) {
                            param.args[2] = forced;
                            logOnce(methodName + ":" + key, methodName + " " + key + " " + original + " -> " + forced);
                        } else {
                            logOnce(methodName + ":" + key, methodName + " " + key + " = " + original);
                        }
                    }
                };
                if (forUser) {
                    XposedHelpers.findAndHookMethod(
                        "android.provider.Settings$System",
                        cl,
                        methodName,
                        ContentResolver.class,
                        String.class,
                        int.class,
                        int.class,
                        writeHook
                    );
                } else {
                    XposedHelpers.findAndHookMethod(
                        "android.provider.Settings$System",
                        cl,
                        methodName,
                        ContentResolver.class,
                        String.class,
                        int.class,
                        writeHook
                    );
                }
            } else {
                XC_MethodHook readHook = new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        String key = (String) param.args[1];
                        int original = (int) param.getResult();
                        int forced = forceSettingValue(key, original);
                        if (forced != original) {
                            param.setResult(forced);
                            logOnce(methodName + ":" + key, methodName + " " + key + " " + original + " -> " + forced);
                        } else {
                            logOnce(methodName + ":" + key, methodName + " " + key + " = " + original);
                        }
                    }
                };
                if (forUser) {
                    XposedHelpers.findAndHookMethod(
                        "android.provider.Settings$System",
                        cl,
                        methodName,
                        ContentResolver.class,
                        String.class,
                        int.class,
                        int.class,
                        readHook
                    );
                } else {
                    XposedHelpers.findAndHookMethod(
                        "android.provider.Settings$System",
                        cl,
                        methodName,
                        ContentResolver.class,
                        String.class,
                        int.class,
                        readHook
                    );
                }
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + " skip Settings.System." + methodName + ": " + t.getMessage());
        }
    }

    private int forceSettingValue(String key, int value) {
        if (key == null) {
            return value;
        }

        if ("recording_settings_resolution_level".equals(key)) {
            return TARGET_RESOLUTION_LEVEL;
        }
        if ("recording_settings_custom_resolution_level".equals(key)) {
            return targetNativeResolutionIndex();
        }
        if ("recording_settings_custom_bit_rate_level".equals(key)) {
            return normalizeBitrateIndex(value);
        }
        if (BITRATE_MODE_KEY.equals(key)) {
            return normalizeBitrateMode(value);
        }
        return value;
    }

    private int normalizeBitrateIndex(int value) {
        if (value < 0 || value >= BITRATE_MBPS_OPTIONS.length) {
            return DEFAULT_BITRATE_INDEX;
        }
        return value;
    }

    private int normalizeBitrateMode(int value) {
        if (value < MODE_AUTO || value > MODE_VBR) {
            return DEFAULT_BITRATE_MODE;
        }
        return value;
    }

    private int targetNativeResolutionIndex() {
        return Boolean.TRUE.equals(sIsTwoKScreen) ? TWO_K_NATIVE_RESOLUTION_INDEX : NON_2K_NATIVE_RESOLUTION_INDEX;
    }

    private boolean isTwoKScreen(ClassLoader cl, Context context) {
        try {
            Object result = XposedHelpers.callStaticMethod(
                XposedHelpers.findClass("c4.u", cl),
                "r",
                context
            );
            return result instanceof Boolean && (Boolean) result;
        } catch (Throwable t) {
            XposedBridge.log(TAG + " cannot detect 2K setting mode: " + t.getMessage());
            return false;
        }
    }

    private void hookVideoConfig(ClassLoader cl) {
        try {
            XposedHelpers.findAndHookMethod(
                "q3.e",
                cl,
                "o",
                int.class,
                int.class,
                int.class,
                RectF.class,
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        Object config = param.getResult();
                        if (config == null) {
                            return;
                        }
                        int bitrate = resolveBitrate(sAppContext);
                        try {
                            XposedHelpers.setIntField(config, "f11348e", bitrate);
                            logOnce("video_config_bitrate", "force VideoRecorderConfig bitrate=" + bitrate);
                        } catch (Throwable t) {
                            XposedBridge.log(TAG + " cannot update VideoRecorderConfig bitrate: " + t.getMessage());
                        }
                    }
                }
            );
            XposedBridge.log(TAG + " hooked q3.e.o video config");
        } catch (Throwable t) {
            XposedBridge.log(TAG + " skip q3.e.o: " + t.getMessage());
        }
    }

    private void hookFinalVideoFormat(ClassLoader cl) {
        try {
            XposedHelpers.findAndHookMethod(
                "u3.o",
                cl,
                "d",
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        Object result = param.getResult();
                        if (!(result instanceof MediaFormat)) {
                            return;
                        }
                        String codecName = null;
                        try {
                            codecName = (String) XposedHelpers.getObjectField(param.thisObject, "f11352i");
                        } catch (Throwable ignored) {
                        }
                        applyVideoFormat((MediaFormat) result, codecName, true, "u3.o.d");
                    }
                }
            );
            XposedBridge.log(TAG + " hooked u3.o.d final video format");
        } catch (Throwable t) {
            XposedBridge.log(TAG + " skip u3.o.d: " + t.getMessage());
        }
    }

    private void hookMediaCodecConfigure() {
        try {
            XposedHelpers.findAndHookMethod(
                MediaCodec.class,
                "configure",
                MediaFormat.class,
                Surface.class,
                MediaCrypto.class,
                int.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        int flags = (int) param.args[3];
                        if ((flags & MediaCodec.CONFIGURE_FLAG_ENCODE) == 0 || !(param.args[0] instanceof MediaFormat)) {
                            return;
                        }
                        applyVideoFormat((MediaFormat) param.args[0], null, false, "MediaCodec.configure");
                    }
                }
            );
            XposedBridge.log(TAG + " hooked MediaCodec.configure");
        } catch (Throwable t) {
            XposedBridge.log(TAG + " skip MediaCodec.configure: " + t.getMessage());
        }
    }

    private void applyVideoFormat(MediaFormat format, String codecName, boolean allowBitrateMode, String source) {
        try {
            String mime = getFormatString(format, "mime");
            if (mime == null || !mime.startsWith("video/")) {
                return;
            }

            int before = getFormatInt(format, "bitrate", -1);
            int bitrate = resolveBitrate(sAppContext);
            format.setInteger("bitrate", bitrate);

            int mode = resolveBitrateMode(sAppContext);
            String modeLabel = "AUTO";
            boolean modeApplied = false;
            if (allowBitrateMode) {
                if (mode == MODE_CBR && supportsBitrateMode(codecName, mime, MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_CBR)) {
                    format.setInteger("bitrate-mode", MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_CBR);
                    modeLabel = "CBR";
                    modeApplied = true;
                } else if (mode == MODE_VBR && supportsBitrateMode(codecName, mime, MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR)) {
                    format.setInteger("bitrate-mode", MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR);
                    modeLabel = "VBR";
                    modeApplied = true;
                }
            }

            String key = source + ":" + mime;
            logOnce(key, source + " video bitrate " + before + " -> " + bitrate + " mode=" + modeLabel + (modeApplied ? " applied" : " skipped"));
        } catch (Throwable t) {
            XposedBridge.log(TAG + " applyVideoFormat failed from " + source + ": " + t.getMessage());
        }
    }

    private String getFormatString(MediaFormat format, String key) {
        try {
            return format.containsKey(key) ? format.getString(key) : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private int getFormatInt(MediaFormat format, String key, int defaultValue) {
        try {
            return format.containsKey(key) ? format.getInteger(key) : defaultValue;
        } catch (Throwable ignored) {
            return defaultValue;
        }
    }

    private boolean supportsBitrateMode(String codecName, String mime, int mode) {
        if (codecName == null || mime == null) {
            return false;
        }
        try {
            MediaCodecInfo[] infos = new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos();
            for (MediaCodecInfo info : infos) {
                if (!info.isEncoder() || !codecName.equals(info.getName())) {
                    continue;
                }
                MediaCodecInfo.CodecCapabilities capabilities = info.getCapabilitiesForType(mime);
                return capabilities.getEncoderCapabilities().isBitrateModeSupported(mode);
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + " cannot query bitrate mode for " + codecName + ": " + t.getMessage());
        }
        return false;
    }

    private static void logOnce(String key, String message) {
        synchronized (sLoggedKeys) {
            if (sLoggedKeys.add(key)) {
                XposedBridge.log(TAG + " " + message);
            }
        }
    }
}
