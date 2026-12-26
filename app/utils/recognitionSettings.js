const STORAGE_KEY = "amount_recognition_settings";
let sessionSettings = null;

function normalize(settings) {
  const clean = (value) => typeof value === "string" ? value.trim() : "";
  return {
    baiduApiKey: clean(settings?.baiduApiKey),
    baiduSecretKey: clean(settings?.baiduSecretKey),
    dashscopeApiKey: clean(settings?.dashscopeApiKey),
    autoRecognize: settings?.autoRecognize !== false,
    remember: settings?.remember === true,
  };
}

export function isConfigured(settings) {
  return Boolean(settings.baiduApiKey && settings.baiduSecretKey && settings.dashscopeApiKey);
}

export function getSettings() {
  if (sessionSettings) return { ...sessionSettings };
  return normalize(uni.getStorageSync(STORAGE_KEY));
}

export function saveSettings(form) {
  const settings = normalize(form);
  if (!isConfigured(settings)) throw new Error("请填写全部密钥");
  if (settings.remember) {
    uni.setStorageSync(STORAGE_KEY, settings);
    sessionSettings = null;
  } else {
    uni.removeStorageSync(STORAGE_KEY);
    sessionSettings = settings;
  }
}

export function clearSettings() {
  uni.removeStorageSync(STORAGE_KEY);
  sessionSettings = null;
}
