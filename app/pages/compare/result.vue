<template>
  <view class="page">
    <view class="compare-panel-header">
      <text class="compare-panel-back" @click="goBack">返回</text>
      <text class="compare-panel-title">资产对比</text>
      <text class="compare-panel-placeholder"></text>
    </view>
    <scroll-view class="compare-panel-body" scroll-y>
      <view
        :class="['compare-card', row.isBaseline ? 'compare-card-baseline' : '']"
        v-for="row in cards"
        :key="row.id"
      >
        <view class="compare-card-head">
          <view class="compare-card-date-wrap">
            <text class="compare-card-date">{{ row.date }}</text>
            <text class="compare-card-tag" v-if="row.isBaseline">基准</text>
          </view>
          <view class="compare-card-total">
            <text class="compare-card-total-label">总资产</text>
            <text
              :class="[
                'compare-card-total-amount',
                row.totalChange
                  ? row.totalChange.diff > 0
                    ? 'up'
                    : 'down'
                  : '',
              ]"
            >¥{{ formatNum(row.total) }}</text>
            <view
              class="cell-change"
              v-if="row.totalChange"
              :class="row.totalChange.diff > 0 ? 'up' : 'down'"
            >
              <text class="cell-change-label">{{ row.changeLabel }}</text>
              <text class="cell-arrow">{{
                row.totalChange.diff > 0 ? "▲" : "▼"
              }}</text>
              <text class="cell-diff"
                >{{ row.totalChange.diff >= 0 ? "+" : "-" }}¥{{
                  formatNum(Math.abs(row.totalChange.diff))
                }}</text
              >
            </view>
          </view>
        </view>
        <view class="compare-card-grid">
          <view
            class="compare-platform"
            v-for="name in platformNames"
            :key="name"
          >
            <text class="compare-platform-name">{{ name }}</text>
            <view v-if="row.cells[name] && row.cells[name].amount !== null">
              <text
                :class="[
                  'compare-platform-amount',
                  row.cells[name].change
                    ? row.cells[name].change.diff > 0
                      ? 'up'
                      : 'down'
                    : '',
                ]"
              >¥{{ formatNum(row.cells[name].amount) }}</text>
              <view
                class="cell-change"
                v-if="row.cells[name].change"
                :class="row.cells[name].change.diff > 0 ? 'up' : 'down'"
              >
                <text class="cell-change-label">{{ row.changeLabel }}</text>
                <text class="cell-arrow">{{
                  row.cells[name].change.diff > 0 ? "▲" : "▼"
                }}</text>
                <text class="cell-diff"
                  >{{ row.cells[name].change.diff >= 0 ? "+" : "-" }}¥{{
                    formatNum(Math.abs(row.cells[name].change.diff))
                  }}</text
                >
              </view>
            </view>
            <text v-else class="cell-empty">-</text>
          </view>
        </view>
      </view>
    </scroll-view>
  </view>
</template>

<script setup>
import { ref } from "vue";
import { onShow } from "@dcloudio/uni-app";
import {
  loadSnapshots,
  loadSelectedIds,
  buildCompareCards,
  formatNum,
} from "../../utils/assetCompare.js";

const cards = ref([]);
const platformNames = ref([]);

onShow(() => {
  const result = buildCompareCards(loadSnapshots(), loadSelectedIds());
  cards.value = result.cards;
  platformNames.value = result.names;
});

function goBack() {
  // 与添加页一致，直接按页面栈返回上一页，不拦截系统返回
  uni.navigateBack();
}
</script>

<style scoped>
.page {
  min-height: 100vh;
  background: #f5f2ed;
  display: flex;
  flex-direction: column;
}
.compare-panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 24px;
  padding-top: calc(var(--status-bar-height) + 12px);
  border-bottom: 1px solid rgba(26, 26, 26, 0.08);
  background: #fffdf9;
}
.compare-panel-back,
.compare-panel-placeholder {
  min-width: 48px;
  padding: 8px 0;
  font-size: 14px;
  color: #6b6b6b;
}
.compare-panel-title {
  font-family: "Noto Serif SC", "Playfair Display", serif;
  font-size: 18px;
  font-weight: 700;
  color: #1a1a1a;
  letter-spacing: 2px;
}
.compare-panel-body {
  flex: 1;
  height: 0;
  padding: 16px 16px 28px;
  box-sizing: border-box;
}
.compare-card {
  background: #fffdf9;
  border: 1px solid rgba(26, 26, 26, 0.06);
  border-radius: 18px;
  padding: 16px;
  margin-bottom: 12px;
}
.compare-card-baseline {
  background: #f7f1e8;
  border-color: rgba(196, 93, 62, 0.12);
}
.compare-card-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 14px;
  margin-bottom: 14px;
  border-bottom: 1px solid rgba(26, 26, 26, 0.06);
}
.compare-card-date-wrap {
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.compare-card-date {
  font-family: "JetBrains Mono", monospace;
  font-size: 14px;
  font-weight: 700;
  color: #1a1a1a;
}
.compare-card-tag {
  align-self: flex-start;
  font-size: 10px;
  font-weight: 700;
  color: #c45d3e;
  letter-spacing: 1px;
  padding: 2px 8px;
  border-radius: 999px;
  background: rgba(196, 93, 62, 0.1);
}
.compare-card-total {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 4px;
}
.compare-card-total-label {
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 1px;
  color: #a0a0a0;
}
.compare-card-total-amount {
  font-family: "JetBrains Mono", monospace;
  font-size: 20px;
  font-weight: 800;
  color: #1a1a1a;
}
.compare-card-grid {
  display: flex;
  flex-wrap: wrap;
  margin: 0 -4px;
}
.compare-platform {
  width: 50%;
  box-sizing: border-box;
  padding: 8px 4px;
}
.compare-platform-name {
  display: block;
  font-size: 11px;
  font-weight: 600;
  color: #8a8178;
  margin-bottom: 4px;
}
.compare-platform-amount {
  display: block;
  font-family: "JetBrains Mono", monospace;
  font-size: 14px;
  font-weight: 700;
  color: #1a1a1a;
}
.cell-change {
  display: flex;
  align-items: center;
  gap: 3px;
  margin-top: 2px;
}
.cell-change-label {
  font-size: 10px;
  font-weight: 600;
  opacity: 0.8;
}
.cell-arrow {
  font-size: 10px;
  flex-shrink: 0;
}
.cell-diff {
  font-family: "JetBrains Mono", monospace;
  font-size: 10px;
  font-weight: 600;
}
.cell-change.up,
.cell-arrow.up,
.compare-card-total-amount.up,
.compare-platform-amount.up {
  color: #c43e3e;
}
.cell-change.down,
.cell-arrow.down,
.compare-card-total-amount.down,
.compare-platform-amount.down {
  color: #2e7d5b;
}
.cell-empty {
  display: block;
  font-size: 14px;
  color: #b0aaa3;
}
@media (min-width: 640px) {
  .compare-platform {
    width: 33.333%;
  }
}
</style>
