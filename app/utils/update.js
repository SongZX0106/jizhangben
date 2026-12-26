/**
 * GitHub 应用更新检测
 *
 * 【如何修改远程 version.json 的地址】
 * 主地址 VERSION_JSON_URL 默认指向 Gitee 仓库根目录的 raw 文件。
 * 备用地址 VERSION_JSON_FALLBACK_URL 指向 GitHub，主地址失败时自动重试。
 * 调用 checkAppUpdate 时也可以传入自定义地址，覆盖默认主地址。
 *
 * 【version.json 应该放在仓库的哪个位置】
 * 建议把仓库根目录的 version.json 放到 master 分支根目录。
 * Gitee raw 地址示例：
 * https://gitee.com/szxio/bookkeeping-app/raw/master/version.json
 * 发版时同步修改远程 version.json 里的 version、changelog、download_url。
 *
 * 【如何在 HBuilderX 云打包时修改 manifest 中的版本号】
 * 1. 用 HBuilderX 打开项目根目录的 manifest.json
 * 2. 在「基础配置」里修改「应用版本名称」（对应 versionName，如 1.2.0）
 * 3. 同时修改「应用版本号」（对应 versionCode，如 102，每次发版建议递增）
 * 4. 保存后执行：发行 -> 原生 App-云打包
 * 本地版本号读取的就是打包后的 versionName（uni.getSystemInfoSync().appVersion）。
 * 远程 version.json 的 version 高于本地 versionName 时，才会弹出更新提醒。
 */

// 主地址：Gitee 仓库根目录 version.json 的 raw 地址（默认分支为 master）
const VERSION_JSON_URL =
  "https://gitee.com/szxio/bookkeeping-app/raw/master/version.json";

// 备用地址：Gitee 请求失败时再尝试 GitHub raw 地址
const VERSION_JSON_FALLBACK_URL =
  "https://raw.githubusercontent.com/SongZX0106/jizhangben/master/version.json";

// 请求超时时间（毫秒），避免网络慢时拖住启动流程
const REQUEST_TIMEOUT = 15000;

/**
 * 读取本地应用版本号
 * 优先使用 uni.getSystemInfoSync().appVersion（对应 manifest.json 的 versionName）
 * App 端若取不到，再回退到 plus.runtime.version
 */
function getLocalVersion() {
  try {
    const info = uni.getSystemInfoSync();
    if (info && info.appVersion) {
      return String(info.appVersion);
    }
  } catch (e) {
    // 读取系统信息失败时继续走后面的兜底逻辑
  }

  // #ifdef APP-PLUS
  try {
    if (typeof plus !== "undefined" && plus.runtime && plus.runtime.version) {
      return String(plus.runtime.version);
    }
  } catch (e) {
    // App 运行时版本读取失败时使用默认值
  }
  // #endif

  return "0.0.0";
}

export function getAppVersion() {
  return getLocalVersion();
}

/**
 * 比较两个语义化版本号
 * 返回值：1 表示 remote 更高，0 表示相同，-1 表示 remote 更低
 */
function compareVersion(remote, local) {
  const remoteParts = String(remote)
    .split(".")
    .map((n) => parseInt(n, 10) || 0);
  const localParts = String(local)
    .split(".")
    .map((n) => parseInt(n, 10) || 0);
  const len = Math.max(remoteParts.length, localParts.length);

  for (let i = 0; i < len; i++) {
    const remoteNum = remoteParts[i] || 0;
    const localNum = localParts[i] || 0;
    if (remoteNum > localNum) return 1;
    if (remoteNum < localNum) return -1;
  }
  return 0;
}

/**
 * 解析远程返回的 version.json
 * GitHub raw 有时会把 JSON 当成字符串返回，这里统一转成对象
 */
function parseVersionInfo(data) {
  if (!data) return null;
  if (typeof data === "string") {
    return JSON.parse(data);
  }
  return data;
}

/**
 * 打开下载地址
 * App 端优先用系统浏览器打开；其他端复制链接，方便用户自行下载
 */
export function openDownloadUrl(downloadUrl) {
  if (!downloadUrl) return;

  // #ifdef APP-PLUS
  try {
    plus.runtime.openURL(downloadUrl);
    return;
  } catch (e) {
    // 打开失败时继续走复制链接
  }
  // #endif

  uni.setClipboardData({
    data: downloadUrl,
    success() {
      uni.showToast({
        title: "下载链接已复制",
        icon: "none",
      });
    },
  });
}

let pendingUpdate = null;

export function consumePendingUpdate() {
  const info = pendingUpdate;
  pendingUpdate = null;
  return info;
}

/**
 * 弹出更新提醒
 * 使用自定义弹框，启动检查时如果界面尚未挂载，先暂存更新信息
 */
function showUpdateModal(remoteInfo) {
  pendingUpdate = remoteInfo;
  uni.$emit("app-update-available", remoteInfo);
}

/**
 * 检查 GitHub 上是否有新版本
 * 启动时默认静默；手动检查时可提示「已是最新版本」
 * @param {string|object} [options] 可选地址，或 { silent, versionUrl }
 */
function handleVersionResponse(res, silent, notifyLatest, notifyFail) {
  try {
    if (!res || res.statusCode !== 200) {
      notifyFail();
      return false;
    }

    const remoteInfo = parseVersionInfo(res.data);
    if (!remoteInfo || !remoteInfo.version) {
      notifyFail();
      return false;
    }

    const localVersion = getLocalVersion();
    if (compareVersion(remoteInfo.version, localVersion) > 0) {
      showUpdateModal(remoteInfo);
    } else {
      notifyLatest();
    }
    return true;
  } catch (e) {
    notifyFail();
    return false;
  }
}

function requestVersionJson(url, timeout, onSuccess, onFail) {
  uni.request({
    url,
    method: "GET",
    timeout,
    success: onSuccess,
    fail: onFail,
  });
}

export function checkAppUpdate(options) {
  const config =
    typeof options === "string"
      ? { versionUrl: options, silent: true }
      : options || {};
  const url = config.versionUrl || VERSION_JSON_URL;
  const silent = config.silent !== false;
  const fallbackUrl =
    !config.versionUrl && url !== VERSION_JSON_FALLBACK_URL
      ? VERSION_JSON_FALLBACK_URL
      : "";

  const notifyLatest = () => {
    if (!silent) {
      uni.showToast({ title: "已是最新版本", icon: "none" });
    }
  };
  const notifyFail = () => {
    if (!silent) {
      uni.showToast({ title: "检查更新失败", icon: "none" });
    }
  };

  const tryFallback = () => {
    if (!fallbackUrl) {
      notifyFail();
      return;
    }
    try {
      requestVersionJson(
        fallbackUrl,
        REQUEST_TIMEOUT,
        (res) => {
          handleVersionResponse(res, silent, notifyLatest, notifyFail);
        },
        notifyFail,
      );
    } catch (e) {
      notifyFail();
    }
  };

  try {
    requestVersionJson(
      url,
      REQUEST_TIMEOUT,
      (res) => {
        if (!res || res.statusCode !== 200) {
          tryFallback();
          return;
        }
        try {
          const remoteInfo = parseVersionInfo(res.data);
          if (!remoteInfo || !remoteInfo.version) {
            tryFallback();
            return;
          }
          handleVersionResponse(res, silent, notifyLatest, notifyFail);
        } catch (e) {
          tryFallback();
        }
      },
      tryFallback,
    );
  } catch (e) {
    tryFallback();
  }
}

export default {
  checkAppUpdate,
  getAppVersion,
  consumePendingUpdate,
  openDownloadUrl,
};
