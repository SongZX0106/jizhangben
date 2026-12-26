<template>
  <view class="page">
    <view class="compare-picker-header">
      <text class="compare-picker-back" @click="goBack">返回</text>
      <text class="compare-picker-title">选择对比快照</text>
      <text class="compare-picker-placeholder"></text>
    </view>
    <view class="compare-picker-hint">
      <text>勾选至少 2 条记录，确认后进入资产对比</text>
    </view>
    <view class="compare-picker-cols">
      <text class="compare-picker-col-check"></text>
      <text class="compare-picker-col-date">日期</text>
      <text class="compare-picker-col-total">总资产</text>
    </view>
    <scroll-view class="compare-picker-list" scroll-y>
      <view
        class="compare-picker-row"
        v-for="item in snapshots"
        :key="item.id"
        @click="toggleSelect(item.id)"
      >
        <view :class="['select-circle', isSelected(item.id) ? 'selected' : '']">
          <text v-if="isSelected(item.id)" class="select-check">✓</text>
        </view>
        <view class="compare-picker-date">
          <text class="compare-picker-date-main">{{ item.date }}</text>
          <text class="compare-picker-date-sub">{{ formatDate(item.date) }}</text>
        </view>
        <text class="compare-picker-total">¥{{ formatNum(item.total) }}</text>
      </view>
    </scroll-view>
    <view class="compare-bar">
      <view class="compare-bar-inner">
        <view class="compare-bar-row">
          <text class="compare-bar-count">已选 {{ selectedIds.length }} 项</text>
          <view class="compare-bar-actions">
            <text class="compare-bar-cancel" @click="goBack">返回</text>
            <text
              :class="['compare-bar-confirm', selectedIds.length < 2 ? 'disabled' : '']"
              @click="startCompare"
            >开始对比</text>
          </view>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { ref } from "vue";
import { onShow } from "@dcloudio/uni-app";
import {
  loadSnapshots,
  withTotals,
  formatNum,
  formatDate,
  saveSelectedIds,
  loadSelectedIds,
} from "../../utils/assetCompare.js";

const snapshots = ref([]);
const selectedIds = ref([]);

onShow(() => {
  snapshots.value = withTotals(loadSnapshots());
  selectedIds.value = loadSelectedIds();
});

function goBack() {
  // 与添加页一致，直接按页面栈返回上一页，不拦截系统返回
  uni.navigateBack();
}

function isSelected(id) {
  return selectedIds.value.includes(id);
}

function toggleSelect(id) {
  const idx = selectedIds.value.indexOf(id);
  if (idx > -1) {
    selectedIds.value.splice(idx, 1);
  } else {
    selectedIds.value.push(id);
  }
  saveSelectedIds(selectedIds.value);
}

function startCompare() {
  if (selectedIds.value.length < 2) {
    uni.showToast({ title: "请至少选择 2 项", icon: "none" });
    return;
  }
  saveSelectedIds(selectedIds.value);
  uni.navigateTo({ url: "/pages/compare/result" });
}
</script>

<style scoped>
.page {
  min-height: 100vh;
  background: #f5f2ed;
  display: flex;
  flex-direction: column;
}
.compare-picker-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 24px;
  padding-top: calc(var(--status-bar-height) + 12px);
  background: #fffdf9;
  border-bottom: 1px solid rgba(26, 26, 26, 0.08);
}
.compare-picker-back,
.compare-picker-placeholder {
  min-width: 48px;
  padding: 8px 0;
  font-size: 14px;
  color: #6b6b6b;
}
.compare-picker-title {
  font-family: "Noto Serif SC", "Playfair Display", serif;
  font-size: 18px;
  font-weight: 700;
  color: #1a1a1a;
  letter-spacing: 2px;
}
.compare-picker-hint {
  padding: 12px 24px 0;
}
.compare-picker-hint text {
  font-size: 12px;
  color: #a0a0a0;
}
.compare-picker-cols {
  display: flex;
  align-items: center;
  padding: 12px 24px 8px;
}
.compare-picker-col-check {
  width: 36px;
  flex-shrink: 0;
}
.compare-picker-col-date {
  flex: 1;
  font-size: 12px;
  font-weight: 700;
  color: #6b6b6b;
  letter-spacing: 1px;
}
.compare-picker-col-total {
  font-size: 12px;
  font-weight: 700;
  color: #6b6b6b;
  letter-spacing: 1px;
  text-align: right;
}
.compare-picker-list {
  flex: 1;
  height: 0;
  padding: 0 16px 120px;
  box-sizing: border-box;
}
.compare-picker-row {
  display: flex;
  align-items: center;
  background: #fffdf9;
  border: 1px solid rgba(26, 26, 26, 0.08);
  border-radius: 14px;
  padding: 14px 16px;
  margin-bottom: 10px;
}
.compare-picker-date {
  flex: 1;
  min-width: 0;
  margin-left: 12px;
}
.compare-picker-date-main {
  display: block;
  font-family: "JetBrains Mono", monospace;
  font-size: 14px;
  font-weight: 600;
  color: #1a1a1a;
}
.compare-picker-date-sub {
  display: block;
  margin-top: 2px;
  font-size: 11px;
  color: #a0a0a0;
}
.compare-picker-total {
  font-family: "JetBrains Mono", monospace;
  font-size: 16px;
  font-weight: 700;
  color: #1a1a1a;
  margin-left: 12px;
}
.select-circle {
  width: 24px;
  height: 24px;
  border-radius: 50%;
  border: 2px solid rgba(26, 26, 26, 0.2);
  display: flex;
  align-items: center;
  justify-content: center;
}
.select-circle.selected {
  background-color: #c45d3e;
  border-color: #c45d3e;
}
.select-check {
  font-size: 12px;
  color: #ffffff;
  font-weight: 700;
}
.compare-bar {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  background: #fffdf9;
  border-top: 1px solid rgba(26, 26, 26, 0.08);
  padding: 16px 24px;
  padding-bottom: calc(16px + env(safe-area-inset-bottom));
}
.compare-bar-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.compare-bar-count {
  font-size: 13px;
  font-weight: 600;
  color: #6b6b6b;
}
.compare-bar-actions {
  display: flex;
  gap: 10px;
}
.compare-bar-cancel {
  font-size: 13px;
  font-weight: 600;
  color: #6b6b6b;
  padding: 8px 20px;
  background: #f5f2ed;
  border-radius: 10px;
}
.compare-bar-confirm {
  font-size: 13px;
  font-weight: 700;
  color: #ffffff;
  padding: 8px 20px;
  background: #1a1a1a;
  border-radius: 10px;
}
.compare-bar-confirm.disabled {
  opacity: 0.35;
  pointer-events: none;
}
</style>
