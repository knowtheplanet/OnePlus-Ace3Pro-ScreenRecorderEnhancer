package io.github.nanguage.audiocaptureunlock;

import android.app.Application;
import android.content.ContentResolver;
import android.content.Context;
import android.content.res.Resources;
import android.database.Cursor;
import android.graphics.RectF;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.media.MediaCrypto;
import android.media.MediaFormat;
import android.net.Uri;
import android.os.Environment;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Surface;
import android.view.WindowManager;
import java.io.File;
import java.io.FileInputStream;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Properties;
import java.util.Set;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class MainHook implements IXposedHookLoadPackage {

    private static final String TAG = "[HookXitong]";
    private static final String MODULE_PACKAGE = "io.github.nanguage.audiocaptureunlock";
    private static final String TARGET_PACKAGE = "com.oplus.screenrecorder";
    private static final String CONFIG_AUTHORITY = MODULE_PACKAGE + ".config";
    private static final String BITRATE_MODE_KEY = "hookxitong_record_bitrate_mode";
    private static final String PREFS_NAME = "screen_recorder_enhancer";
    private static final String PREF_BITRATE_INDEX = "bitrate_index";
    private static final String PREF_BITRATE_MODE = "bitrate_mode";
    private static final String EXTERNAL_CONFIG_FILE = "screen_recorder_enhancer.properties";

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
    private static volatile XSharedPreferences sPrefs;
    private static volatile String sLastConfigSnapshot;
    private static volatile Properties sExternalConfig;
    private static volatile long sExternalConfigModified = Long.MIN_VALUE;
    private static volatile int[] sExternalMarkerConfig;
    private static volatile long sExternalMarkerModified = Long.MIN_VALUE;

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
        hookRecorderSelection(cl);
        hookRecorderStartEntryPoints(cl);
        hookRecorderConstructors(cl);
        hookRecorderLifecycle(cl);
        hookRecorderSettings(cl);
        hookVideoConfig(cl);
        hookFinalVideoFormat(cl);
        hookMediaCodecLifecycle();
        hookMediaCodecConfigure();
        hookMediaFormatDiagnostics();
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
        hookResolutionSupportGate(cl, "q4.c");
        hookResolutionSupportGate(cl, "c4.c");
    }

    private void hookResolutionSupportGate(ClassLoader cl, String className) {
        try {
            XposedHelpers.findAndHookMethod(
                className,
                cl,
                "a",
                int.class,
                int.class,
                int.class,
                boolean.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        int width = (int) param.args[1];
                        int height = (int) param.args[2];
                        if (width > 0 && height > 0 && width <= 4096 && height <= 4096) {
                            param.setResult(true);
                            logOnce("resolution_gate_" + className, className + ".a allow resolution " + width + "x" + height);
                        }
                    }
                }
            );
            XposedBridge.log(TAG + " hooked " + className + ".a resolution gate");
        } catch (Throwable t) {
            XposedBridge.log(TAG + " skip " + className + ".a: " + t.getMessage());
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
                        String tupleClassName = tupleReturnTypeName(param.method);
                        Object forced = buildForcedResolutionTuple(cl, getContextFromL0(param.thisObject), tupleClassName, "l0.e");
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
        hookStaticContextTuple(cl, "e4.b", "b", "t7.n");
        hookStaticContextTuple(cl, "e4.b", "d", "t7.n");
        hookStaticContextTuple(cl, "q3.b", "b", "d7.n");
        hookStaticContextTuple(cl, "q3.b", "d", "d7.n");
    }

    private void hookRecorderSelection(ClassLoader cl) {
        hookRecorderSelection(cl, "e4.f", "F", "r4.a", "f8688h");
        hookRecorderSelection(cl, "q3.e", "B", "d4.a", "f10726f");
    }

    private void hookRecorderSelection(ClassLoader cl, String className, String methodName, String dataClassName, String recorderField) {
        try {
            Class<?> recorderDataClass = XposedHelpers.findClass(dataClassName, cl);
            XposedHelpers.findAndHookMethod(
                className,
                cl,
                methodName,
                recorderDataClass,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        XposedBridge.log(TAG + " diag " + className + "." + methodName + " recorder selection enter this=" + describeObject(param.thisObject) + " arg=" + describeObject(param.args[0]));
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        XposedBridge.log(TAG + " diag " + className + "." + methodName + " recorder selection exit recorder=" + describeObject(readField(param.thisObject, recorderField)));
                    }
                }
            );
            XposedBridge.log(TAG + " hooked " + className + "." + methodName + " recorder selection");
        } catch (Throwable t) {
            XposedBridge.log(TAG + " skip " + className + "." + methodName + " recorder selection: " + t.getMessage());
        }
    }

    private void hookRecorderStartEntryPoints(ClassLoader cl) {
        hookRecorderStartEntryPoints(cl, "e4.f", "P", "r4.a", "E", "f8688h", "f8689i", "f8692l", "f8697q", "f8693m", "f8694n");
        hookRecorderStartEntryPoints(cl, "q3.e", "K", "d4.a", "A", "f10726f", "f10727g", "f10730j", "f10734n", "f10731k", "f10732l");
    }

    private void hookRecorderStartEntryPoints(
            ClassLoader cl,
            String className,
            String startMethodName,
            String dataClassName,
            String initMethodName,
            String recorderField,
            String displayField,
            String projectionField,
            String configField,
            String widthField,
            String heightField) {
        try {
            Class<?> recorderDataClass = XposedHelpers.findClass(dataClassName, cl);
            XposedHelpers.findAndHookMethod(
                className,
                cl,
                startMethodName,
                recorderDataClass,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        XposedBridge.log(TAG + " diag " + className + "." + startMethodName + " startRecord enter this=" + describeObject(param.thisObject) + " arg=" + describeObject(param.args[0]));
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        XposedBridge.log(TAG + " diag " + className + "." + startMethodName + " startRecord exit recorder=" + describeObject(readField(param.thisObject, recorderField)) + " display=" + describeObject(readField(param.thisObject, displayField)) + " projection=" + describeObject(readField(param.thisObject, projectionField)));
                    }
                }
            );
            XposedBridge.log(TAG + " hooked " + className + "." + startMethodName + " startRecord");
        } catch (Throwable t) {
            XposedBridge.log(TAG + " skip " + className + "." + startMethodName + " startRecord: " + t.getMessage());
        }

        try {
            XposedHelpers.findAndHookMethod(
                className,
                cl,
                initMethodName,
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        XposedBridge.log(TAG + " diag " + className + "." + initMethodName + " initVideoRecorder exit config=" + describeObject(readField(param.thisObject, configField)) + " width=" + describeObject(readField(param.thisObject, widthField)) + " height=" + describeObject(readField(param.thisObject, heightField)));
                    }
                }
            );
            XposedBridge.log(TAG + " hooked " + className + "." + initMethodName + " initVideoRecorder");
        } catch (Throwable t) {
            XposedBridge.log(TAG + " skip " + className + "." + initMethodName + " initVideoRecorder: " + t.getMessage());
        }
    }

    private void hookRecorderConstructors(ClassLoader cl) {
        hookRecorderConstructor(cl, "i4.e");
        hookRecorderConstructor(cl, "i4.l");
        hookRecorderConstructor(cl, "u3.e");
        hookRecorderConstructor(cl, "u3.l");
    }

    private void hookRecorderConstructor(ClassLoader cl, String className) {
        try {
            Class<?> recorderClass = XposedHelpers.findClass(className, cl);
            XposedBridge.hookAllConstructors(
                recorderClass,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        XposedBridge.log(TAG + " diag " + className + ".<init> enter args=" + Arrays.toString(param.args));
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        XposedBridge.log(TAG + " diag " + className + ".<init> exit instance=" + describeObject(param.thisObject) + " config=" + describeRecorderConfig(param.thisObject));
                    }
                }
            );
            XposedBridge.log(TAG + " hooked " + className + " constructors");
        } catch (Throwable t) {
            XposedBridge.log(TAG + " skip " + className + " constructors: " + t.getMessage());
        }
    }

    private void hookRecorderLifecycle(ClassLoader cl) {
        hookNoArgLifecycle(cl, "i4.e", "w", "i4.DynamicVideoRecorder.initMediaCodec");
        hookNoArgLifecycle(cl, "i4.l", "v", "i4.FixedVideoRecorder.initMediaCodec");
        hookNoArgLifecycle(cl, "i4.e", "D", "i4.DynamicVideoRecorder.start");
        hookNoArgLifecycle(cl, "i4.l", "B", "i4.FixedVideoRecorder.start");
        hookNoArgLifecycle(cl, "u3.e", "w", "u3.DynamicVideoRecorder.initMediaCodec");
        hookNoArgLifecycle(cl, "u3.l", "v", "u3.FixedVideoRecorder.initMediaCodec");
        hookNoArgLifecycle(cl, "u3.e", "D", "u3.DynamicVideoRecorder.start");
        hookNoArgLifecycle(cl, "u3.l", "B", "u3.FixedVideoRecorder.start");
    }

    private void hookStaticContextTuple(ClassLoader cl, String className, String methodName, String tupleClassName) {
        try {
            XposedHelpers.findAndHookMethod(
                className,
                cl,
                methodName,
                Context.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        Object forced = buildForcedResolutionTuple(cl, (Context) param.args[0], tupleClassName, className + "." + methodName);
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
            Object context = readFirstNonNullField(instance, "f7983a", "f8156a");
            return context instanceof Context ? (Context) context : null;
        } catch (Throwable t) {
            XposedBridge.log(TAG + " cannot read l0 context: " + t.getMessage());
            return null;
        }
    }

    private Context getContextFromMultiRecorder(Object instance) {
        if (instance == null) {
            return null;
        }
        try {
            Object context = readFirstNonNullField(instance, "f8685e", "f10723c");
            return context instanceof Context ? (Context) context : null;
        } catch (Throwable t) {
            XposedBridge.log(TAG + " cannot read recorder context: " + t.getMessage());
            return null;
        }
    }

    private Object buildForcedResolutionTuple(ClassLoader cl, Context context, String tupleClassName, String source) {
        try {
            int[] size = resolveRecordSize(context);
            int bitrate = resolveBitrate(context);
            Class<?> tupleClass = XposedHelpers.findClass(tupleClassName, cl);
            Object tuple = XposedHelpers.newInstance(
                tupleClass,
                Integer.valueOf(size[0]),
                Integer.valueOf(size[1]),
                Integer.valueOf(bitrate)
            );
            XposedBridge.log(TAG + " force selected resolution via " + source + " tuple=" + tupleClassName + " " + size[0] + "x" + size[1] + " bitrate=" + bitrate);
            return tuple;
        } catch (Throwable t) {
            XposedBridge.log(TAG + " build forced tuple failed via " + source + " type=" + tupleClassName + ": " + t.getMessage());
            return null;
        }
    }

    private String tupleReturnTypeName(Object method) {
        if (method instanceof java.lang.reflect.Method) {
            Class<?> returnType = ((java.lang.reflect.Method) method).getReturnType();
            if (returnType != null && returnType.getName() != null) {
                return returnType.getName();
            }
        }
        return "t7.n";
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
        int bitrate = BITRATE_MBPS_OPTIONS[index] * 1_000_000;
        logConfigSnapshot(index, bitrate, resolveBitrateMode(context));
        return bitrate;
    }

    private int resolveBitrateIndex(Context context) {
        int saved = readModuleConfigInt(context, PREF_BITRATE_INDEX, -1);
        int index = saved >= 0
                ? saved
                : (context == null ? DEFAULT_BITRATE_INDEX : readIntSetting(context, "recording_settings_custom_bit_rate_level", DEFAULT_BITRATE_INDEX));
        return normalizeBitrateIndex(index);
    }

    private int resolveBitrateMode(Context context) {
        return normalizeBitrateMode(readModuleConfigInt(context, PREF_BITRATE_MODE, DEFAULT_BITRATE_MODE));
    }

    private int resolveBitrateIndexForSettingValue(int value) {
        int saved = readModuleConfigInt(sAppContext, PREF_BITRATE_INDEX, -1);
        return normalizeBitrateIndex(saved >= 0 ? saved : value);
    }

    private int readModuleConfigInt(Context context, String key, int defaultValue) {
        Integer markerValue = readExternalMarkerConfigInt(key);
        if (markerValue != null) {
            return markerValue;
        }
        Integer externalValue = readExternalConfigInt(key);
        if (externalValue != null) {
            return externalValue;
        }
        Integer providerValue = readProviderConfigInt(context, key);
        if (providerValue != null) {
            return providerValue;
        }
        return readModulePrefInt(key, defaultValue);
    }

    private Integer readExternalMarkerConfigInt(String key) {
        int[] markerConfig = readExternalMarkerConfig();
        if (markerConfig == null) {
            return null;
        }
        if (PREF_BITRATE_INDEX.equals(key)) {
            return Integer.valueOf(markerConfig[0]);
        }
        if (PREF_BITRATE_MODE.equals(key)) {
            return Integer.valueOf(markerConfig[1]);
        }
        return null;
    }

    private int[] readExternalMarkerConfig() {
        try {
            File dir = getExternalConfigDir();
            if (dir == null) {
                return null;
            }

            File bestFile = null;
            int bestBitrate = -1;
            int bestMode = -1;
            long bestModified = Long.MIN_VALUE;
            for (int bitrate = 0; bitrate < BITRATE_MBPS_OPTIONS.length; bitrate++) {
                for (int mode = MODE_AUTO; mode <= MODE_VBR; mode++) {
                    File marker = new File(dir, markerName(bitrate, mode));
                    if (!marker.isFile()) {
                        continue;
                    }
                    long modified = marker.lastModified();
                    if (bestFile == null || modified >= bestModified) {
                        bestFile = marker;
                        bestBitrate = bitrate;
                        bestMode = mode;
                        bestModified = modified;
                    }
                }
            }

            if (bestFile == null) {
                return null;
            }

            int[] cached = sExternalMarkerConfig;
            if (cached == null || bestModified != sExternalMarkerModified || cached[0] != bestBitrate || cached[1] != bestMode) {
                cached = new int[] {bestBitrate, bestMode};
                sExternalMarkerConfig = cached;
                sExternalMarkerModified = bestModified;
                XposedBridge.log(TAG + " loaded external marker " + bestFile.getAbsolutePath());
            }
            return cached;
        } catch (Throwable t) {
            logOnce("external_marker", "external marker read failed: " + t.getMessage());
            return null;
        }
    }

    private String markerName(int bitrateIndex, int modeIndex) {
        return "config_b" + bitrateIndex + "_m" + modeIndex + ".marker";
    }

    private Integer readExternalConfigInt(String key) {
        try {
            File config = getExternalConfigFile();
            if (config == null || !config.isFile()) {
                return null;
            }

            long modified = config.lastModified();
            Properties properties = sExternalConfig;
            if (properties == null || modified != sExternalConfigModified) {
                Properties loaded = new Properties();
                try (FileInputStream input = new FileInputStream(config)) {
                    loaded.load(input);
                }
                sExternalConfig = loaded;
                sExternalConfigModified = modified;
                properties = loaded;
                XposedBridge.log(TAG + " loaded external config " + config.getAbsolutePath());
            }

            String value = properties.getProperty(key);
            if (value == null) {
                return null;
            }
            return Integer.valueOf(Integer.parseInt(value.trim()));
        } catch (Throwable t) {
            logOnce("external_config_" + key, "external config read " + key + " failed: " + t.getMessage());
            return null;
        }
    }

    private File getExternalConfigFile() {
        try {
            File dir = getExternalConfigDir();
            return dir == null ? null : new File(dir, EXTERNAL_CONFIG_FILE);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private File getExternalConfigDir() {
        try {
            File root = Environment.getExternalStorageDirectory();
            if (root == null) {
                return null;
            }
            return new File(new File(root, "Android/media"), MODULE_PACKAGE);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private Integer readProviderConfigInt(Context context, String key) {
        if (context == null) {
            return null;
        }

        Cursor cursor = null;
        try {
            Uri uri = Uri.parse("content://" + CONFIG_AUTHORITY + "/settings/" + key);
            cursor = context.getContentResolver().query(uri, new String[] {"key", "value"}, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int valueIndex = cursor.getColumnIndex("value");
                if (valueIndex >= 0) {
                    return cursor.getInt(valueIndex);
                }
            }
        } catch (Throwable t) {
            logOnce("provider_" + key, "provider read " + key + " failed: " + t.getMessage());
        } finally {
            if (cursor != null) {
                try {
                    cursor.close();
                } catch (Throwable ignored) {
                }
            }
        }
        return null;
    }

    private int readModulePrefInt(String key, int defaultValue) {
        try {
            XSharedPreferences prefs = getModulePrefs();
            if (prefs == null || !prefs.contains(key)) {
                return defaultValue;
            }
            return prefs.getInt(key, defaultValue);
        } catch (Throwable t) {
            logOnce("prefs_" + key, "read prefs " + key + " failed: " + t.getMessage());
            return defaultValue;
        }
    }

    private XSharedPreferences getModulePrefs() {
        XSharedPreferences prefs = sPrefs;
        if (prefs == null) {
            synchronized (MainHook.class) {
                prefs = sPrefs;
                if (prefs == null) {
                    prefs = new XSharedPreferences(MODULE_PACKAGE, PREFS_NAME);
                    try {
                        prefs.makeWorldReadable();
                    } catch (Throwable ignored) {
                    }
                    sPrefs = prefs;
                    logOnce("prefs_file", "using prefs file " + prefs.getFile());
                }
            }
        }
        try {
            prefs.reload();
        } catch (Throwable t) {
            logOnce("prefs_reload", "prefs reload failed: " + t.getMessage());
        }
        return prefs;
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
            return resolveBitrateIndexForSettingValue(value);
        }
        if (BITRATE_MODE_KEY.equals(key)) {
            return resolveBitrateMode(sAppContext);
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
        String[] classNames = {"q4.u", "c4.u"};
        for (String className : classNames) {
            try {
                Object result = XposedHelpers.callStaticMethod(
                    XposedHelpers.findClass(className, cl),
                    "r",
                    context
                );
                if (result instanceof Boolean) {
                    boolean isTwoK = (Boolean) result;
                    XposedBridge.log(TAG + " detect 2K setting mode via " + className + ".r -> " + isTwoK);
                    return isTwoK;
                }
            } catch (Throwable t) {
                XposedBridge.log(TAG + " skip " + className + ".r 2K detection: " + t.getMessage());
            }
        }
        XposedBridge.log(TAG + " cannot detect 2K setting mode, fallback false");
        return false;
    }

    private void hookVideoConfig(ClassLoader cl) {
        hookVideoConfig(cl, "e4.f", "r");
        hookVideoConfig(cl, "q3.e", "o");
    }

    private void hookVideoConfig(ClassLoader cl, String className, String methodName) {
        try {
            XposedHelpers.findAndHookMethod(
                className,
                cl,
                methodName,
                int.class,
                int.class,
                int.class,
                RectF.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        Context context = sAppContext != null ? sAppContext : getContextFromMultiRecorder(param.thisObject);
                        int desiredBitrate = resolveBitrate(context);
                        int originalBitrate = (int) param.args[2];
                        int mode = resolveBitrateMode(context);
                        XposedBridge.log(TAG + " diag " + className + "." + methodName + " buildVideoConfig width=" + param.args[0] + " height=" + param.args[1] + " originalBitrate=" + originalBitrate + " desiredBitrate=" + desiredBitrate + " mode=" + modeLabel(mode));
                        if (originalBitrate != desiredBitrate) {
                            param.args[2] = desiredBitrate;
                            XposedBridge.log(TAG + " force buildVideoConfig bitrate " + originalBitrate + " -> " + desiredBitrate);
                        }
                    }
                }
            );
            XposedBridge.log(TAG + " hooked " + className + "." + methodName + " video config");
        } catch (Throwable t) {
            XposedBridge.log(TAG + " skip " + className + "." + methodName + ": " + t.getMessage());
        }
    }

    private void hookFinalVideoFormat(ClassLoader cl) {
        hookFinalVideoFormat(cl, "i4.o", "f9477i");
        hookFinalVideoFormat(cl, "u3.o", "f11352i");
    }

    private void hookFinalVideoFormat(ClassLoader cl, String className, String codecFieldName) {
        try {
            XposedHelpers.findAndHookMethod(
                className,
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
                        Object codecField = readField(param.thisObject, codecFieldName);
                        if (codecField instanceof String) {
                            codecName = (String) codecField;
                        }
                        MediaFormat format = (MediaFormat) result;
                        XposedBridge.log(TAG + " " + className + ".d final format codec=" + codecName + " format=" + String.valueOf(format));
                        applyVideoFormat(format, codecName, true, className + ".d");
                    }
                }
            );
            XposedBridge.log(TAG + " hooked " + className + ".d final video format");
        } catch (Throwable t) {
            XposedBridge.log(TAG + " skip " + className + ".d: " + t.getMessage());
        }
    }

    private void hookMediaCodecLifecycle() {
        hookMediaCodecFactory("createByCodecName");
        hookMediaCodecFactory("createEncoderByType");
        hookMediaCodecCallback();
        hookMediaCodecStart();
        hookMediaCodecInputSurface();
    }

    private void hookMediaCodecFactory(String methodName) {
        try {
            XposedHelpers.findAndHookMethod(
                MediaCodec.class,
                methodName,
                String.class,
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        Object result = param.getResult();
                        if (!(result instanceof MediaCodec)) {
                            return;
                        }
                        MediaCodec codec = (MediaCodec) result;
                        XposedBridge.log(TAG + " diag MediaCodec." + methodName + " request=" + param.args[0] + " -> " + describeCodec(codec));
                    }
                }
            );
            XposedBridge.log(TAG + " hooked MediaCodec." + methodName);
        } catch (Throwable t) {
            XposedBridge.log(TAG + " skip MediaCodec." + methodName + ": " + t.getMessage());
        }
    }

    private void hookMediaCodecCallback() {
        try {
            XposedHelpers.findAndHookMethod(
                MediaCodec.class,
                "setCallback",
                MediaCodec.Callback.class,
                android.os.Handler.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        MediaCodec codec = (MediaCodec) param.thisObject;
                        XposedBridge.log(TAG + " diag MediaCodec.setCallback enter " + describeCodec(codec) + " callback=" + describeObject(param.args[0]) + " handler=" + describeObject(param.args[1]));
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        MediaCodec codec = (MediaCodec) param.thisObject;
                        XposedBridge.log(TAG + " diag MediaCodec.setCallback exit " + describeCodec(codec));
                    }
                }
            );
            XposedBridge.log(TAG + " hooked MediaCodec.setCallback");
        } catch (Throwable t) {
            XposedBridge.log(TAG + " skip MediaCodec.setCallback: " + t.getMessage());
        }
    }

    private void hookMediaCodecStart() {
        hookNoArgMediaCodec("start");
    }

    private void hookMediaCodecInputSurface() {
        hookNoArgMediaCodec("createInputSurface");
    }

    private void hookNoArgMediaCodec(String methodName) {
        try {
            XposedHelpers.findAndHookMethod(
                MediaCodec.class,
                methodName,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        XposedBridge.log(TAG + " diag MediaCodec." + methodName + " enter " + describeCodec((MediaCodec) param.thisObject));
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        Object result = param.getResult();
                        if (result instanceof Surface) {
                            XposedBridge.log(TAG + " diag MediaCodec." + methodName + " exit " + describeCodec((MediaCodec) param.thisObject) + " surface=" + describeObject(result));
                        } else {
                            XposedBridge.log(TAG + " diag MediaCodec." + methodName + " exit " + describeCodec((MediaCodec) param.thisObject));
                        }
                    }
                }
            );
            XposedBridge.log(TAG + " hooked MediaCodec." + methodName);
        } catch (Throwable t) {
            XposedBridge.log(TAG + " skip MediaCodec." + methodName + ": " + t.getMessage());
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
                        String codecName = null;
                        try {
                            codecName = ((MediaCodec) param.thisObject).getName();
                        } catch (Throwable ignored) {
                        }
                        MediaFormat format = param.args[0] instanceof MediaFormat ? (MediaFormat) param.args[0] : null;
                        XposedBridge.log(TAG + " diag MediaCodec.configure enter codec=" + codecName + " flags=" + flags + " format=" + String.valueOf(format));
                        if ((flags & MediaCodec.CONFIGURE_FLAG_ENCODE) == 0 || format == null) {
                            XposedBridge.log(TAG + " diag MediaCodec.configure skip non-encode flags=" + flags + " codec=" + codecName);
                            return;
                        }
                        applyVideoFormat(format, codecName, true, "MediaCodec.configure");
                    }
                }
            );
            XposedBridge.log(TAG + " hooked MediaCodec.configure");
        } catch (Throwable t) {
            XposedBridge.log(TAG + " skip MediaCodec.configure: " + t.getMessage());
        }
    }

    private void hookMediaFormatDiagnostics() {
        hookCreateVideoFormat();
        hookMediaFormatSetInteger();
    }

    private void hookCreateVideoFormat() {
        try {
            XposedHelpers.findAndHookMethod(
                MediaFormat.class,
                "createVideoFormat",
                String.class,
                int.class,
                int.class,
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        Object result = param.getResult();
                        if (result instanceof MediaFormat) {
                            XposedBridge.log(TAG + " diag MediaFormat.createVideoFormat mime=" + param.args[0] + " width=" + param.args[1] + " height=" + param.args[2] + " -> " + String.valueOf(result));
                        }
                    }
                }
            );
            XposedBridge.log(TAG + " hooked MediaFormat.createVideoFormat");
        } catch (Throwable t) {
            XposedBridge.log(TAG + " skip MediaFormat.createVideoFormat: " + t.getMessage());
        }
    }

    private void hookMediaFormatSetInteger() {
        try {
            XposedHelpers.findAndHookMethod(
                MediaFormat.class,
                "setInteger",
                String.class,
                int.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        String key = (String) param.args[0];
                        if (!isInterestingMediaFormatKey(key) || !isVideoMediaFormat(param.thisObject)) {
                            return;
                        }
                        XposedBridge.log(TAG + " diag MediaFormat.setInteger enter key=" + key + " value=" + param.args[1] + " format=" + String.valueOf(param.thisObject));
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        String key = (String) param.args[0];
                        if (!isInterestingMediaFormatKey(key) || !isVideoMediaFormat(param.thisObject)) {
                            return;
                        }
                        XposedBridge.log(TAG + " diag MediaFormat.setInteger exit key=" + key + " value=" + param.args[1] + " format=" + String.valueOf(param.thisObject));
                    }
                }
            );
            XposedBridge.log(TAG + " hooked MediaFormat.setInteger");
        } catch (Throwable t) {
            XposedBridge.log(TAG + " skip MediaFormat.setInteger: " + t.getMessage());
        }
    }

    private void applyVideoFormat(MediaFormat format, String codecName, boolean allowBitrateMode, String source) {
        try {
            String beforeFormat = String.valueOf(format);
            String mime = getFormatString(format, "mime");
            if (mime == null || !mime.startsWith("video/")) {
                XposedBridge.log(TAG + " " + source + " skip non-video format codec=" + codecName + " format=" + beforeFormat);
                return;
            }

            int before = getFormatInt(format, "bitrate", -1);
            int bitrate = resolveBitrate(sAppContext);
            format.setInteger("bitrate", bitrate);

            int mode = resolveBitrateMode(sAppContext);
            String requestedMode = modeLabel(mode);
            boolean modeApplied = allowBitrateMode && forceBitrateMode(format, mode, codecName, source);

            XposedBridge.log(TAG + " " + source + " video bitrate " + before + " -> " + bitrate + " mode=" + requestedMode + (modeApplied ? " applied" : " default") + " codec=" + codecName + " before=" + beforeFormat + " after=" + String.valueOf(format));
        } catch (Throwable t) {
            XposedBridge.log(TAG + " applyVideoFormat failed from " + source + ": " + t.getMessage());
        }
    }

    private boolean forceBitrateMode(MediaFormat format, int mode, String codecName, String source) {
        if (mode == MODE_AUTO) {
            return false;
        }
        try {
            if (mode == MODE_CBR) {
                format.setInteger("bitrate-mode", MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_CBR);
                XposedBridge.log(TAG + " " + source + " forced bitrate-mode=CBR" + (codecName == null ? "" : " for " + codecName));
                return true;
            }
            if (mode == MODE_VBR) {
                format.setInteger("bitrate-mode", MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR);
                XposedBridge.log(TAG + " " + source + " forced bitrate-mode=VBR" + (codecName == null ? "" : " for " + codecName));
                return true;
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + " " + source + " failed to force bitrate-mode " + modeLabel(mode) + ": " + t.getMessage());
        }
        return false;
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

    private boolean isVideoMediaFormat(Object instance) {
        if (!(instance instanceof MediaFormat)) {
            return false;
        }
        try {
            String format = String.valueOf(instance);
            return format.contains("mime=video/") || format.contains("video/");
        } catch (Throwable ignored) {
            return false;
        }
    }

    private boolean isInterestingMediaFormatKey(String key) {
        if (key == null) {
            return false;
        }
        return "mime".equals(key)
            || "bitrate".equals(key)
            || "bitrate-mode".equals(key)
            || "frame-rate".equals(key)
            || "i-frame-interval".equals(key)
            || "color-format".equals(key)
            || "profile".equals(key)
            || "level".equals(key)
            || key.startsWith("video-qp")
            || key.startsWith("vendor.");
    }

    private Object readField(Object instance, String fieldName) {
        if (instance == null) {
            return null;
        }
        try {
            return XposedHelpers.getObjectField(instance, fieldName);
        } catch (Throwable ignored) {
            try {
                return Integer.valueOf(XposedHelpers.getIntField(instance, fieldName));
            } catch (Throwable ignoredInt) {
                try {
                    return Boolean.valueOf(XposedHelpers.getBooleanField(instance, fieldName));
                } catch (Throwable ignoredBool) {
                    return null;
                }
            }
        }
    }

    private Object readFirstNonNullField(Object instance, String... fieldNames) {
        if (instance == null || fieldNames == null) {
            return null;
        }
        for (String fieldName : fieldNames) {
            Object value = readField(instance, fieldName);
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private String describeRecorderConfig(Object instance) {
        if (instance == null) {
            return "null";
        }
        Object config = readFirstNonNullField(
            instance,
            "f9392b",
            "f9446c",
            "f11267b",
            "f11321c",
            "f8697q",
            "f10734n"
        );
        if (config != null) {
            return String.valueOf(config);
        }
        return "missing:" + instance.getClass().getName();
    }

    private void logConfigSnapshot(int index, int bitrate, int mode) {
        String snapshot = "index=" + index + " bitrate=" + bitrate + " mode=" + modeLabel(mode);
        if (!snapshot.equals(sLastConfigSnapshot)) {
            sLastConfigSnapshot = snapshot;
            XposedBridge.log(TAG + " config " + snapshot);
        }
    }

    private void hookNoArgLifecycle(ClassLoader cl, String className, String methodName, String label) {
        try {
            XposedHelpers.findAndHookMethod(
                className,
                cl,
                methodName,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        XposedBridge.log(TAG + " diag " + label + " enter this=" + describeObject(param.thisObject));
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        XposedBridge.log(TAG + " diag " + label + " exit this=" + describeObject(param.thisObject));
                    }
                }
            );
            XposedBridge.log(TAG + " hooked " + label);
        } catch (Throwable t) {
            XposedBridge.log(TAG + " skip " + label + ": " + t.getMessage());
        }
    }

    private String modeLabel(int mode) {
        if (mode == MODE_CBR) {
            return "CBR";
        }
        if (mode == MODE_VBR) {
            return "VBR";
        }
        return "AUTO";
    }

    private String describeObject(Object object) {
        if (object == null) {
            return "null";
        }
        return object.getClass().getSimpleName() + "@" + Integer.toHexString(System.identityHashCode(object));
    }

    private String describeCodec(MediaCodec codec) {
        if (codec == null) {
            return "null";
        }
        String codecName = null;
        try {
            codecName = codec.getName();
        } catch (Throwable ignored) {
        }
        String suffix = codecName == null ? "" : " name=" + codecName;
        return codec.getClass().getSimpleName() + "@" + Integer.toHexString(System.identityHashCode(codec)) + suffix;
    }

    private static void logOnce(String key, String message) {
        synchronized (sLoggedKeys) {
            if (sLoggedKeys.add(key)) {
                XposedBridge.log(TAG + " " + message);
            }
        }
    }
}
