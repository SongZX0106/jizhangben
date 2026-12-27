<template>
  <view class="page">
    <view class="main">
      <view class="tools-header">
        <text class="tools-title">工具箱</text>
        <text class="tools-subtitle">Tools</text>
      </view>
      <template v-if="isAndroid">
        <button class="row card medical" @click="openMedical">
          <view class="info">
            <text class="title">医疗报销助手</text>
            <text class="note">分类拍摄材料、汇总发票，一键打包</text>
          </view>
          <text class="guide-link">进入 ›</text>
        </button>
        <view class="row heading">
          <text class="title">红果跳过助手</text>
          <text :class="['badge', { active: enabled && (splash || swipe) }]">{{ status }}</text>
        </view>
        <text class="note">仅在红果免费短剧的竖屏页面生效。倒计时未结束时会继续尝试上滑；提示画在画面上、读不到文字时，也会按互动广告页识别。</text>
        <view class="card">
          <view class="row option">
            <view class="info">
              <text class="label">开屏跳过</text>
              <text class="note">出现可用的「跳过」按钮时，点击一次。</text>
            </view>
            <switch color="#c45d3e" :disabled="!installed" :checked="splash"
              @change="update($event.detail.value, swipe)" />
          </view>
          <view class="row option">
            <view class="info">
              <text class="label">剧中广告上滑</text>
              <text class="note">{{ supportsSwipe ? "出现继续观看提示或互动广告页后自动上滑；倒计时未结束时会再试。" : "需要 Android 7.0 或更高版本。" }}</text>
            </view>
            <switch color="#c45d3e" :disabled="!installed || !supportsSwipe" :checked="swipe"
              @change="update(splash, $event.detail.value)" />
          </view>
        </view>
        <view v-if="installed" class="card access">
          <text class="label">系统无障碍服务 · {{ enabled ? "已开启" : "未开启" }}</text>
          <text class="note">助手通过无障碍服务读取红果界面控件，并按上方设置点击或上滑。只在本机判断，不保存或上传页面内容。</text>
          <text class="note">{{ enabled ? "关闭两个开关可暂停操作。要撤销授权，请在系统设置中关闭服务。" : "先打开上方需要的功能，再到系统设置中启用「时迹 · 红果跳过助手」。" }}</text>
          <button class="action" @click="openSettings">{{ enabled ? "管理无障碍服务" : "前往无障碍设置" }}</button>
        </view>
        <view v-else class="card access">
          <text class="label">当前版本未加载安卓服务</text>
          <text class="note">请使用包含红果跳过助手的安卓安装包或自定义基座。仅更新页面无法安装系统服务。</text>
        </view>
        <view v-if="installed" class="card guide">
          <button class="row guide-toggle" @click="guideOpen = !guideOpen">
            <text class="label">小米手机设置图解</text>
            <text class="guide-link">{{ guideOpen ? "收起 ▲" : "展开 ▼" }}</text>
          </button>
          <view v-if="guideOpen" class="guide-body">
            <text class="guide-caption">以小米手机为例，其他机型的菜单名称可能不同。点图可放大。</text>
            <view v-for="(step, index) in guideSteps" :key="step.title" class="guide-step">
              <view class="step-heading">
                <text class="step-number">{{ index + 1 }}</text>
                <text class="step-title">{{ step.title }}</text>
              </view>
              <text class="note">{{ step.detail }}</text>
              <view class="step-image" :style="{ paddingTop: step.height }" @click="previewGuide">
                <image class="guide-image" :src="guideImage" mode="widthFix"
                  :style="{ transform: 'translateY(-' + step.offset + ')' }"
                  :aria-label="step.title + '，点击查看完整图解'" />
              </view>
            </view>
            <text class="guide-check">返回工具箱，确认「系统无障碍服务」显示「已开启」，并至少打开上方一个功能。</text>
            <button v-if="!enabled" class="guide-settings" @click="openSettings">前往无障碍设置 ›</button>
          </view>
        </view>
      </template>
    </view>
    <BottomNav active="tools" />
    <UpdateModal />
  </view>
</template>

<script setup>
import { computed, ref } from "vue";
import { onShow } from "@dcloudio/uni-app";
import BottomNav from "../../components/BottomNav.vue";
import UpdateModal from "../../components/UpdateModal.vue";
import { getHelperState, openHelperSettings, setHelperOptions } from "@/uni_modules/shiji-hongguo";

const isAndroid = uni.getSystemInfoSync().platform === "android";
function openMedical() {
  uni.navigateTo({ url: "/pages/medical/index" });
}

const installed = ref(false);
const enabled = ref(false);
const splash = ref(false);
const swipe = ref(false);
const supportsSwipe = ref(true);
const guideOpen = ref(false);
const guideImage = "/static/hongguo/xiaomi-guide.png";
// 三步共用一张正方形示意图，按原图高度的百分比分段显示，点击查看全图。
const guideSteps = [
  {
    title: "找到「已下载的应用」",
    detail: "进入「辅助功能」的「通用」页，向下滑到「权限管控」，点「已下载的应用」。",
    offset: "0%", height: "28%",
  },
  {
    title: "选择「时迹 · 红果跳过助手」",
    detail: "在列表中点开这一项。图中是开启后的状态，首次设置时可能显示「已关闭」。",
    offset: "31%", height: "31%",
  },
  {
    title: "打开顶部的「启用」开关",
    detail: "阅读系统权限提示，确认同意后再开启。下方的音量键快捷方式可以保持关闭。",
    offset: "67%", height: "33%",
  },
];

function previewGuide() {
  uni.previewImage({ urls: [guideImage], current: guideImage });
}

const status = computed(() => {
  if (!installed.value) return "未加载";
  if (!splash.value && !swipe.value) return "已暂停";
  return enabled.value ? "已启用" : "待授权";
});

function refresh() {
  if (!isAndroid) return;
  try {
    const flags = getHelperState().split(",");
    if (flags.length !== 4) {
      installed.value = false;
      return;
    }
    const nextEnabled = flags[0] === "true";
    installed.value = true;
    enabled.value = nextEnabled;
    splash.value = flags[1] === "true";
    swipe.value = flags[2] === "true";
    supportsSwipe.value = flags[3] === "true";
  } catch {
    installed.value = false;
  }
}
onShow(refresh);

function update(nextSplash, nextSwipe) {
  try {
    if (!setHelperOptions(nextSplash, nextSwipe)) throw new Error();
  } catch {
    uni.showToast({ title: "设置未保存，请检查安装包", icon: "none" });
  }
  refresh();
}

function openSettings() {
  try {
    if (openHelperSettings()) return;
  } catch {}
  uni.showModal({
    title: "请手动打开设置",
    content: "在手机设置中搜索「无障碍」或「辅助功能」，找到「时迹 · 红果跳过助手」。小米手机可参考工具箱里的设置图解。",
    showCancel: false,
  });
}
</script>

<style scoped>
.page { min-height: 100vh; background: #f5f2ed; color: #1a1a1a; }
.main {
  max-width: 640px;
  margin: 0 auto;
  padding: 56px 20px 110px;
  padding-top: calc(var(--status-bar-height) + 24px);
  padding-bottom: calc(110px + env(safe-area-inset-bottom));
}
.tools-header { display: flex; align-items: baseline; margin-bottom: 24px; }
.tools-title { font-family: "Noto Serif SC", serif; font-size: 30px; font-weight: 900; letter-spacing: 4px; }
.tools-subtitle { font-family: "Playfair Display", serif; margin-left: 12px; font-size: 11px; color: #867f77; letter-spacing: 3px; text-transform: uppercase; }
.row { display: flex; align-items: center; justify-content: space-between; }
.heading { margin-bottom: 10px; }
.title { font-size: 22px; font-weight: 700; }
.badge { font-size: 12px; padding: 5px 10px; border-radius: 12px; color: #746962; background: #ece6de; }
.active { color: #296940; background: #e0ece2; }
.card { background: #fffdf9; border-radius: 14px; margin-top: 18px; padding: 0 16px; border: 1px solid #eae4dc; }
.option { padding: 18px 0; }
.medical { padding: 20px 16px; margin-bottom: 32px; text-align: left; line-height: 1.5; color: #1a1a1a; }
.medical::after { border: 0; }
.option + .option { border-top: 1px solid #eee8e0; }
.info { flex: 1; margin-right: 12px; }
.label { font-size: 15px; font-weight: 600; }
.note { display: block; margin-top: 6px; font-size: 13px; line-height: 1.65; color: #6b625c; }
.access { padding: 18px 16px; }
.action { margin-top: 18px; background: #1a1a1a; color: #fffdf9; font-size: 15px; border-radius: 10px; line-height: 46px; }
.guide-toggle, .guide-settings {
  padding: 0;
  background: transparent;
  color: #1a1a1a;
  line-height: 1.5;
  font-size: 14px;
}
.guide-toggle::after, .guide-settings::after { border: 0; }
.guide-toggle { padding: 16px 0; }
.guide-link { font-size: 12px; color: #a74a30; }
.guide-body { padding-bottom: 16px; }
.guide-caption, .guide-check { display: block; color: #6b625c; font-size: 13px; line-height: 1.65; }
.guide-step { margin-top: 20px; }
.step-heading { display: flex; align-items: center; }
.step-number {
  flex-shrink: 0;
  width: 21px;
  line-height: 21px;
  margin-right: 8px;
  border-radius: 50%;
  background: #f7e7dd;
  color: #9e422a;
  font-size: 12px;
  text-align: center;
  font-weight: 700;
}
.step-title { font-size: 14px; font-weight: 600; }
.step-image { position: relative; overflow: hidden; border-radius: 10px; background: #f3f3f3; margin-top: 10px; }
.guide-image { position: absolute; top: 0; left: 0; width: 100%; }
.guide-check { margin-top: 18px; padding-top: 14px; border-top: 1px solid #eee8e0; }
.guide-settings { margin-top: 10px; padding: 10px 0; color: #a74a30; font-weight: 600; }
</style>
