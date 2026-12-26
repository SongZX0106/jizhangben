@file:Suppress("UNCHECKED_CAST", "USELESS_CAST", "INAPPLICABLE_JVM_NAME", "UNUSED_ANONYMOUS_PARAMETER")
package uts.sdk.modules.shijiHongguo;
import io.dcloud.uniapp.*;
import io.dcloud.uniapp.extapi.*;
import io.dcloud.uts.*;
import io.dcloud.uts.Map;
import io.dcloud.uts.Set;
import kotlinx.coroutines.CoroutineScope;
import kotlinx.coroutines.Deferred;
import kotlinx.coroutines.Dispatchers;
import kotlinx.coroutines.async;
import io.dcloud.uts.UTSAndroid;
fun getHelperState(): String {
    val context = UTSAndroid.getAppContext();
    if (context == null) {
        return "missing";
    }
    return HongguoService.state(context);
}
fun setHelperOptions(splash: Boolean, swipe: Boolean): Boolean {
    val context = UTSAndroid.getAppContext();
    if (context == null) {
        return false;
    }
    return HongguoService.configure(context, splash, swipe);
}
fun openHelperSettings(): Boolean {
    val activity = UTSAndroid.getUniActivity();
    if (activity == null) {
        return false;
    }
    return HongguoService.openSettings(activity);
}
fun getHelperStateByJs(): String {
    return getHelperState();
}
fun setHelperOptionsByJs(splash: Boolean, swipe: Boolean): Boolean {
    return setHelperOptions(splash, swipe);
}
fun openHelperSettingsByJs(): Boolean {
    return openHelperSettings();
}
