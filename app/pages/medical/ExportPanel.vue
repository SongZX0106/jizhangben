<template>
  <view>
    <text class="help">ZIP 未加密，请核对接收人。选择发票将附上票面费用汇总和待核对原件。</text>
    <view class="group-title">材料原件</view>
    <text v-if="!available.length" class="help">暂无可导出的原件</text>
    <checkbox-group @change="groups = $event.detail.value">
      <label v-for="g in available" :key="g.title" class="field">
        <checkbox :value="g.title" :checked="groups.includes(g.title)" color="#b45033" />
          <text>{{ g.title === '基本信息' ? '基本信息图片' : g.title }} · {{ g.files.length }} 份</text>
      </label>
    </checkbox-group>
    <view v-if="record.info.some(item => item.value)" class="group-title">基本信息 · 文字</view>
    <checkbox-group @change="chooseFields">
      <view v-for="(item,i) in record.info" :key="i">
        <label v-if="item.value" class="field">
          <checkbox :value="String(i)" :checked="fields.includes(i)" color="#b45033" />
          <text>{{ item.label }}</text>
        </label>
      </view>
    </checkbox-group>
    <button class="primary" @click="run('save')">保存 ZIP 到手机</button>
    <button class="secondary" @click="run('share')">通过系统分享 ZIP</button>
  </view>
</template>
<script setup>
import { ref, computed } from "vue";
import { archivePlan, materialSections } from "../../utils/medicalRecord.js";
import { toast } from "../../utils/medicalStore.js";
const props = defineProps({ record: Object });
const emit = defineEmits(["export"]);
const available = computed(() => materialSections(props.record).filter(g => g.files.length));
const groups = ref(available.value.filter(g => !["基本信息", "身份证明"].includes(g.title)).map(g => g.title));
const fields = ref([]);
function chooseFields(e) { fields.value = e.detail.value.map(Number); }
function run(op) {
  const plan = archivePlan(props.record, groups.value, fields.value);
  if (!plan.entries.length) return toast("请至少选择一项内容");
  emit("export", op, plan);
}
</script>
<style scoped>
@import "./medical.css";
.group-title { margin: 18px 0 4px; font-weight: 650; }
.primary { margin-top: 20px; }
</style>
