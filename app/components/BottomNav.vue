<template>
  <view class="dock">
    <button class="tab" :class="{ selected: active === 'assets' }" @click="open('assets')">
      <uni-icons :type="active === 'assets' ? 'wallet-filled' : 'wallet'" :size="22"
        :color="active === 'assets' ? '#a34328' : '#625c56'" />
      <text>资产快照</text>
    </button>
    <button class="tab" :class="{ selected: active === 'tools' }" @click="open('tools')">
      <uni-icons :type="active === 'tools' ? 'settings-filled' : 'settings'" :size="22"
        :color="active === 'tools' ? '#a34328' : '#625c56'" />
      <text>工具箱</text>
    </button>
  </view>
</template>

<script setup>
const props = defineProps({ active: { type: String, required: true } });
let navigating = false;

function open(destination) {
  if (navigating || destination === props.active) return;
  navigating = true;
  const complete = () => { navigating = false; };
  if (destination === "tools") {
    uni.navigateTo({ url: "/pages/tools/index", animationType: "none", complete });
  } else {
    // 返回原来的时间线，保留滚动位置，避免反复切换时堆叠页面。
    const pages = getCurrentPages();
    if (pages[pages.length - 2]?.route === "pages/index/index") {
      uni.navigateBack({ delta: 1, animationType: "none", complete });
    } else {
      uni.reLaunch({ url: "/pages/index/index", complete });
    }
  }
}
</script>

<style scoped>
.dock {
  position: fixed;
  z-index: 40;
  bottom: 14px;
  bottom: calc(14px + env(safe-area-inset-bottom));
  left: 16px;
  right: 16px;
  margin: 0 auto;
  max-width: 384px;
  display: flex;
  align-items: center;
  padding: 7px;
  border-radius: 36px;
  background: rgba(255, 253, 249, 0.96);
  border: 1px solid rgba(255, 255, 255, 0.9);
  box-shadow: 0 8px 28px rgba(53, 39, 28, 0.15), 0 1px 3px rgba(53, 39, 28, 0.08);
}
@supports ((backdrop-filter: blur(1px)) or (-webkit-backdrop-filter: blur(1px))) {
  .dock {
    background: rgba(255, 253, 249, 0.76);
    -webkit-backdrop-filter: blur(20px) saturate(160%);
    backdrop-filter: blur(20px) saturate(160%);
  }
}
.tab {
  display: flex;
  justify-content: center;
  align-items: center;
  margin: 0;
  padding: 0;
  height: 48px;
  border-radius: 24px;
  line-height: 1.2;
  flex: 1;
  background: transparent;
  color: #625c56;
  font-size: 14px;
  font-weight: 500;
  transition: background-color 0.18s, color 0.18s;
}
.tab::after { border: none; }
.tab text { margin-left: 6px; }
.tab.selected { color: #a34328; background: rgba(196, 93, 62, 0.13); font-weight: 700; }
@media (max-width: 340px) {
  .dock { left: 8px; right: 8px; }
  .tab { font-size: 13px; }
  .tab text { margin-left: 3px; }
}
</style>
