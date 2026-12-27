import { medicalAction, medicalStore } from "@/uni_modules/shiji-medical";
import { unreferenced, upgradeVisit } from "./medicalRecord.js";

export const toast = title => uni.showToast({ title, icon: "none", duration: 2600 });
export const confirm = (title, content, confirmText = "确定") => new Promise(resolve => {
  uni.showModal({ title, content, confirmText, confirmColor: "#b65034",
    success: res => resolve(res.confirm), fail: () => resolve(false) });
});

export function readDb() {
  try {
    const db = { visits: [], profiles: [], ...JSON.parse(medicalStore("")) };
    db.visits.forEach(upgradeVisit);
    return db;
  } catch {
    uni.showModal({ title: "无法读取医疗档案", content: "请使用 Android 6.0 及以上系统，并确认已重新制作包含医疗报销插件的自定义基座。已有档案请勿卸载或清除数据。", showCancel: false });
    return null;
  }
}

export function saveDb(db, removed = []) {
  try {
    if (medicalStore(JSON.stringify(db)) !== "ok") throw new Error();
  } catch {
    toast("保存失败，请检查存储空间后重试");
    return false;
  }
  const names = unreferenced(db, removed);
  if (names.length) action("delete", { names }).catch(e => toast(e.message));
  return true;
}

// 原生选择器一次只保留一个回调。重拍后需要先清理旧原件，再开始识别新照片。
let lastAction = Promise.resolve();
export function action(op, payload = {}) {
  const next = lastAction.then(() => callNative(op, payload));
  lastAction = next.catch(() => {});
  return next;
}

function callNative(op, payload) {
  return new Promise((resolve, reject) => {
    medicalAction(JSON.stringify({ op, ...payload }), raw => {
      try {
        const data = JSON.parse(raw);
        if (data.error) reject(new Error(data.error));
        else resolve(data);
      } catch { reject(new Error("本地插件返回异常")); }
    });
  });
}

export function saveProgress(db, id, values) {
  const visit = db.visits.find(v => v.id === id);
  if (!visit) return false;
  const previous = { status: visit.status, paid: visit.paid };
  Object.assign(visit, values);
  if (saveDb(db)) return true;
  Object.assign(visit, previous);
  return false;
}

// 插件按文件名读取私有目录，返回已按 EXIF 转正的本地显示副本，不会请求 OCR。
export async function photoData(file) {
  const { base64 } = await action("image", { name: file.name });
  if (!base64) throw new Error("无法读取原件");
  return "data:image/jpeg;base64," + base64;
}
