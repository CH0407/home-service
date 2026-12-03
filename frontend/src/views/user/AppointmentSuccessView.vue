<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getAppointment } from '@/api/appointments'

/** 预约成功回执：对应旧版 appointment/success.html */
const route = useRoute()
const router = useRouter()
const detail = ref(null)

onMounted(async () => {
  try {
    detail.value = await getAppointment(route.params.id)
  } catch {
    detail.value = null
  }
})
</script>

<template>
  <div class="success">
    <el-result icon="success" title="预约提交成功" sub-title="平台会尽快确认并安排服务人员上门">
      <template #extra>
        <div class="receipt">
          <p><span>预约编号</span><strong>{{ detail?.id ?? route.params.id }}</strong></p>
          <p><span>服务项目</span><strong>{{ detail?.itemName ?? '--' }}</strong></p>
          <p><span>上门日期</span><strong>{{ detail?.serviceDate ?? '--' }}</strong></p>
          <p><span>时间段</span><strong>{{ detail?.timeSlot ?? '--' }}</strong></p>
          <p><span>上门地址</span><strong>{{ detail?.address ?? '--' }}</strong></p>
        </div>
        <div class="actions">
          <el-button type="primary" @click="router.push('/appointments')">查看我的预约</el-button>
          <el-button @click="router.push('/dashboard')">返回工作台</el-button>
        </div>
      </template>
    </el-result>
  </div>
</template>

<style scoped>
.success {
  padding: 30px 0;
}

.receipt {
  max-width: 420px;
  margin: 0 auto 18px;
  padding: 16px 18px;
  border-radius: 14px;
  border: 1px dashed #cbd5e1;
  background: #fff;
  text-align: left;
}

.receipt p {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  margin: 8px 0;
  font-size: 14px;
}

.receipt span {
  color: var(--hs-text-muted);
}

.actions {
  display: flex;
  justify-content: center;
  gap: 10px;
}
</style>
