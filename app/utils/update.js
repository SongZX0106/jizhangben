/**
 * GitHub 应用更新检测
 *
 * 【如何修改 GitHub 远程 version.json 的地址】
 * 把下面的 VERSION_JSON_URL 改成你自己仓库的 raw 地址即可。
 * 格式：https://raw.githubusercontent.com/<GitHub用户名>/<仓库名>/<分支名>/version.json
 * 例如：https://raw.githubusercontent.com/SongZX0106/jizhangben/master/version.json
 * 调用 checkAppUpdate 时也可以传入自定义地址，覆盖默认值。
 *
 * 【version.json 应该放在 GitHub 仓库的哪个位置】
 * 建议把项目根目录的 version.json 上传到 GitHub 仓库根目录。
 * 然后用 raw 地址访问，例如：
 * https://raw.githubusercontent.com/SongZX0106/jizhangben/master/version.json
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

// 默认远程版本文件地址：GitHub 仓库根目录 version.json 的 raw 地址（默认分支为 master）
const VERSION_JSON_URL =
  "https://raw.githubusercontent.com/SongZX0106/jizhangben/master/version.json";

// 请求超时时间（毫秒），避免网络慢时拖住启动流程
const REQUEST_TIMEOUT = 5000;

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
function openDownloadUrl(downloadUrl) {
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

/**
 * 弹出更新提醒
 * 标题、确认按钮文案按产品要求固定
 */
function showUpdateModal(remoteInfo) {
  uni.showModal({
    title: "发现新版本",
    content: remoteInfo.changelog || "发现新版本，建议立即更新。",
    confirmText: "立即更新",
    success(res) {
      if (res.confirm) {
        openDownloadUrl(remoteInfo.download_url);
      }
    },
  });
}

/**
 * 检查 GitHub 上是否有新版本
 * 无更新、请求失败、超时都会静默处理，不影响正常启动
 * @param {string} [versionUrl] 可选，覆盖默认的 version.json 地址
 */
export function checkAppUpdate(versionUrl) {
  const url = versionUrl || VERSION_JSON_URL;

  try {
    uni.request({
      url,
      method: "GET",
      timeout: REQUEST_TIMEOUT,
      success(res) {
        try {
          // 非 200 视为请求失败，静默返回
          if (!res || res.statusCode !== 200) return;

          const remoteInfo = parseVersionInfo(res.data);
          if (!remoteInfo || !remoteInfo.version) return;

          const localVersion = getLocalVersion();
          // 仅当远程版本高于本地版本时提示更新
          if (compareVersion(remoteInfo.version, localVersion) > 0) {
            showUpdateModal(remoteInfo);
          }
        } catch (e) {
          // 解析或比对失败时静默处理
        }
      },
      fail() {
        // 网络失败或超时，静默处理，不影响启动
      },
    });
  } catch (e) {
    // 调用 uni.request 本身异常时也静默处理
  }
}

export default {
  checkAppUpdate,
};
