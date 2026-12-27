<template>
  <view v-if="item" class="veil" @click.self="close" @touchmove.stop.prevent>
    <view class="sheet claim">
      <view class="grip"></view>
      <view class="row">
        <text class="sheet-title">报销进度</text>
        <view class="close-btn" @click="close"><uni-icons type="closeempty" size="20" color="#625d54" /></view>
      </view>
      <text class="help">{{ item.date }} · {{ item.hospital }}</text>
      <view class="segmented">
        <view v-for="s in statuses" :key="s" :class="['choice', { selected: status === s }]" @click="status=s">{{ s }}</view>
      </view>
      <template v-if="status === '已报销'">
        <text class="bold">商保实际赔付</text>
        <view class="currency"><text>¥</text>
          <input v-model="paid" type="digit" :focus="focusAmount" placeholder="到账金额，可稍后填" :adjust-position="true" :cursor-spacing="110" @confirm="save" />
        </view>
        <text v-if="remaining != null" :class="['help', { danger:remaining < 0 }]">
          {{ remaining < 0 ? '赔付高于已计入的个人承担，请核对发票和金额' : '赔付后个人承担  ¥' + yuan(remaining) }}
        </text>
      </template>
      <text v-else-if="item.paid" class="help danger">改回此进度会清空本次赔付 ¥{{ item.paid }}，确认后生效。</text>
      <text v-else class="help">{{ status === '已提交' ? '材料已交给理赔员。到账后可直接在列表登记赔付。' : '材料还在整理中，交给理赔员后可标记已提交。' }}</text>
      <button class="primary" @click="save">保存进度</button>
    </view>
  </view>
</template>
<script setup>
import { ref, computed } from "vue";
import { statuses, claimUpdate, expenses } from "../../utils/medicalRecord.js";
import { cents, yuan } from "../../utils/medicalInvoice.js";
import { toast } from "../../utils/medicalStore.js";
const emit = defineEmits(["save"]);
const item = ref(null), status = ref(""), paid = ref(""), focusAmount = ref(false);
const remaining = computed(() => cents(paid.value) == null ? null : expenses([item.value]).personal - cents(paid.value));
function open(visit, settle = false) {
  status.value = settle ? "已报销" : visit.status;
  paid.value = visit.paid ?? "";
  focusAmount.value = settle;
  item.value = visit;
}
function close() {
  const active = !!item.value;
  item.value = null;
  return active;
}
function save() {
  try { emit("save", item.value.id, claimUpdate(status.value, paid.value)); }
  catch (e) { toast(e.message); }
}
defineExpose({ open, close });
</script>
<style scoped>
@import "./medical.css";
.segmented { display: flex; padding: 4px; background: #f1ede6; border-radius: 13px; margin: 22px 0; }
.choice { flex: 1; text-align: center; line-height: 42px; color: #71695e; border-radius: 10px; }
.selected { background: #fff; color: #214f45; font-weight: 700; box-shadow: 0 2px 6px #62422216; }
.currency { margin-top: 12px; display: flex; gap: 10px; align-items: center; border-bottom: 1px solid #c8bcab; padding: 10px 0; font-size: 24px; }
.currency input { flex: 1; font-size: 24px; height: 36px; }
.claim .primary { margin: 24px 0 0; }
</style>
