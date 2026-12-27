<template>
  <view v-if="db" class="medical">
    <view class="hero">
      <view class="row">
        <picker mode="date" fields="year" :value="year" @change="changeYear">
          <view class="year">{{ year }} 年 <uni-icons type="down" size="13" color="#fffaf1" /></view>
        </picker>
        <text>{{ rows.length }} 次就诊</text>
      </view>
      <text class="caption">个人承担 · 已扣商保赔付</text>
      <view class="money"><text class="symbol">¥</text>{{ yuan(annual.net) }}</view>
      <view class="row totals">
        <view v-for="item in metrics" :key="item.key">
          <text>{{ item.label }}</text><text class="figure">{{ yuan(annual[item.key]) }}</text>
        </view>
      </view>
      <text v-if="annual.pending" class="warning">{{ annual.pending }} 张发票待核对或重复，未计入费用</text>
      <text v-if="annual.net < 0" class="warning">赔付高于已计入的个人承担，请核对金额。</text>
    </view>
    <view class="row heading">
      <text>就诊记录</text>
      <button class="create" @click="open()"><uni-icons type="plusempty" color="#fff" size="15" /> 新建报销</button>
    </view>
    <view class="filters">
      <view v-for="s in tabs" :key="s" :class="['filter',{active:s===filter}]" @click="filter=s">
        {{ s }}<text v-if="s==='已提交' && submitted" class="count">{{ submitted }}</text>
      </view>
    </view>
    <view v-if="!filtered.length" class="card empty">
      <uni-icons type="calendar" size="34" color="#9c9386" />
      <view>{{ rows.length ? '暂无「' + filter + '」记录' : '本年还没有就诊记录' }}</view>
      <text v-if="rows.length" class="link" @click="filter='全部'">查看全部</text>
      <text v-else class="sub">新建后即可拍摄材料或导入电子发票</text>
    </view>
    <view v-for="row in filtered" :key="row.id" class="card record">
      <view class="row">
        <text class="sub" @click="open(row.id)">{{ row.date }} · {{ row.kind }}</text>
        <view :class="['status',{wait:row.status==='已提交',done:row.status==='已报销'}]" @click="editor.open(row)">
          <view class="dot"></view>{{ row.status }} <uni-icons type="down" size="12" color="currentColor" />
        </view>
      </view>
      <view class="row open-record" @click="open(row.id)">
        <view>
          <view class="headline">{{ row.hospital }}</view>
          <view class="sub">{{ row.note ? row.note + ' · ' : '' }}{{ row.files }} 份材料 <text v-if="row.pending" class="danger">· {{ row.pending }} 张待核对</text></view>
        </view>
        <uni-icons type="right" size="18" color="#9f968a" />
      </view>
      <view class="row foot">
        <view @click="open(row.id)">
          <view class="sub">个人承担</view>
          <text class="numeric">¥ {{ yuan(row.net) }}</text>
        </view>
        <view v-if="row.status==='已报销' && row.paid!==''" class="received" @click="editor.open(row,true)">已赔付 ¥{{ yuan(row.payout) }} ›</view>
        <view v-else :class="['quick',{settle:row.status!=='待报销'}]" @click="advance(row)">
          {{ row.status==='待报销' ? '标记已提交' : '登记赔付' }}
        </view>
      </view>
    </view>
    <view class="row heading"><text>报销设置</text><text class="link" @click="settings">识别设置 ›</text></view>
    <view class="card">
      <view class="row"><text>发票云识别</text><switch color="#b65237" :checked="!!db.cloud" @change="setCloud" /></view>
      <text class="help">电子发票优先本机解析。开启后，照片和单页 PDF 中未识别完整的发票会使用现有识别密钥。其他分类不会上传。</text>
      <view v-if="db.profiles.length" class="divider">
        <text class="bold">常用档案</text>
        <view v-for="(profile,i) in db.profiles" :key="profile.id" class="row">
          <text>{{ profile.label }}{{ i === 0 ? ' · 默认带入' : '' }}</text>
          <view class="buttons"><text v-if="i" class="link" @click="setDefault(i)">设默认</text><text class="link" @click="remove(i)">删除</text></view>
        </view>
      </view>
    </view>
    <text class="help">文字档案加密保存在本机，原件存入应用私有目录。卸载或清除数据会丢失档案，请及时导出。</text>
    <ClaimEditor ref="editor" @save="saveClaim" />
  </view>
</template>
<script setup>
import { computed, ref } from "vue";
import { onShow, onBackPress } from "@dcloudio/uni-app";
import { readDb, saveDb, confirm, toast, saveProgress } from "../../utils/medicalStore.js";
import { allFiles, expenses, profileFiles, statuses } from "../../utils/medicalRecord.js";
import { yuan } from "../../utils/medicalInvoice.js";
import ClaimEditor from "./ClaimEditor.vue";

const tabs = ["全部", ...statuses];
const editor = ref(null), filter = ref("全部");
const year = ref(String(new Date().getFullYear()));
const db = ref(null);
const metrics = [{ key:"total", label:"总费用" }, { key:"insurance", label:"医保支付" }, { key:"paid", label:"商保赔付" }];
onShow(() => {
  db.value = readDb();
  const last = uni.getStorageSync("medical_last_year");
  if (last) {
    year.value = last;
    uni.removeStorageSync("medical_last_year");
  }
});
onBackPress(() => editor.value?.close() || false);
const visits = computed(() => (db.value?.visits || []).filter(v => v.date.startsWith(year.value))
  .sort((a,b) => b.date.localeCompare(a.date)));
const rows = computed(() => visits.value.map(v => {
  const { net, paid, pending } = expenses([v]);
  return { ...v, net, payout: paid, pending, files: allFiles(v).length };
}));
const annual = computed(() => expenses(visits.value));
const submitted = computed(() => rows.value.filter(v => v.status === "已提交").length);
const filtered = computed(() => rows.value.filter(v => filter.value === "全部" || v.status === filter.value));
function changeYear(e) {
  year.value = e.detail.value.slice(0,4);
  filter.value = "全部";
}
function advance(row) {
  if (row.status === "待报销" && !row.paid) saveClaim(row.id, { status:"已提交", paid:"" });
  else editor.value.open(row, true);
}
function saveClaim(id, values) {
  if (!saveProgress(db.value, id, values)) return;
  editor.value.close();
  toast("已更新为「" + values.status + "」");
}
function open(id) {
  if (!id) filter.value = '全部';
  uni.navigateTo({ url: "/pages/medical/visit" + (id ? "?id=" + id : "") });
}
function settings() { uni.navigateTo({ url: "/pages/settings/recognition" }); }
async function setCloud(e) {
  const enabled = e.detail.value;
  db.value.cloud = enabled;
  if (enabled && !await confirm("启用发票云识别？", "发票图像可能含姓名、证件号及医疗信息。图像副本将发送给百度 OCR，需要时识别文字会发送给阿里云百炼，服务可能计费。可随时关闭。", "同意开启")) db.value.cloud = false;
  if (!saveDb(db.value)) db.value = readDb();
}
function setDefault(i) {
  db.value.profiles.unshift(...db.value.profiles.splice(i,1));
  if (!saveDb(db.value)) db.value = readDb();
}
async function remove(i) {
  if (!await confirm("删除常用档案？","既有就诊记录中的信息和材料会保留。","删除")) return;
  const [profile] = db.value.profiles.splice(i,1);
  if (!saveDb(db.value,profileFiles(profile))) db.value = readDb();
}
</script>
<style scoped>
@import "./medical.css";
.year { font-size: 17px; font-weight: 600; display: flex; align-items: center; gap: 6px; }
.create { margin: 0; width: auto; flex: 0 0 auto; display: flex; align-items: center; justify-content: center; gap: 4px; line-height: 36px; font-size: 14px; border-radius: 11px; background: #b75030; padding: 0 14px; color: #fff; }
.filters { display: flex; gap: 5px; margin-bottom: 14px; }
.filter { flex: 1; display: flex; gap: 4px; align-items: center; justify-content: center; color: #766f67; font-size: 14px; line-height: 35px; border-radius: 11px; white-space: nowrap; }
.active { background: #e0e9e1; color: #214f40; font-weight: 650; }
.count { background: #fffaf2; font-size: 11px; min-width: 17px; border-radius: 9px; text-align: center; line-height: 17px; color: #3d6252; }
.empty { text-align: center; color: #625d54; padding: 38px 16px; line-height: 2; }
.record { padding: 14px 17px 16px; }
.open-record { padding: 7px 0 14px; }
.foot { border-top: 1px solid #eee8df; padding-top: 12px; }
.numeric { font-size: 19px; font-weight: 650; }
.headline { font-size: 18px; margin-bottom: 6px; font-weight: 700; }
.received { color: #286553; font-size: 14px; padding: 10px 0; }
</style>
