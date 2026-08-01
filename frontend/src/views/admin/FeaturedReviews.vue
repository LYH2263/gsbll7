<template>
  <div class="space-y-4">
    <div class="bg-white p-4 rounded-xl shadow-sm border border-gray-100 flex flex-wrap items-end gap-4">
      <div>
        <label class="text-xs text-gray-500 block mb-1">景点</label>
        <el-select v-model="filterAttraction" placeholder="全部景点" clearable class="w-44" @change="loadData">
          <el-option v-for="a in attractions" :key="a.id" :label="a.name" :value="a.id" />
        </el-select>
      </div>
      <div>
        <label class="text-xs text-gray-500 block mb-1">精选状态</label>
        <el-select v-model="filterFeatured" placeholder="全部" clearable class="w-32" @change="loadData">
          <el-option label="已精选" :value="true" />
          <el-option label="未精选" :value="false" />
        </el-select>
      </div>
      <div>
        <label class="text-xs text-gray-500 block mb-1">标签</label>
        <el-select v-model="filterTag" placeholder="全部标签" clearable class="w-32" @change="loadData">
          <el-option v-for="t in REVIEW_TAGS" :key="t" :label="t" :value="t" />
        </el-select>
      </div>
      <el-button @click="onReset">重置</el-button>
      <div class="flex-grow"></div>
      <div class="text-sm text-gray-500">按质量分排序，高质量评价优先推荐为精选候选</div>
    </div>

    <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
      <el-table :data="pagedList" style="width: 100%" border>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column label="用户" width="100">
          <template #default="{ row }">{{ row.username }}</template>
        </el-table-column>
        <el-table-column label="景点" width="110">
          <template #default="{ row }">{{ row.attractionName }}</template>
        </el-table-column>
        <el-table-column label="评分" width="130">
          <template #default="{ row }">
            <el-rate :model-value="row.rating" disabled size="small" />
          </template>
        </el-table-column>
        <el-table-column label="评价原文" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ row.content }}</template>
        </el-table-column>
        <el-table-column label="质量分" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="qualityType(getQualityScore(row.id))" size="small">{{ getQualityScore(row.id) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="有用" width="70" align="center">
          <template #default="{ row }">{{ row.helpfulCount || 0 }}</template>
        </el-table-column>
        <el-table-column label="展示位" width="110" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.featured" type="success" size="small">{{ positionLabel(row.featuredPosition) }}</el-tag>
            <span v-else class="text-gray-300 text-xs">-</span>
          </template>
        </el-table-column>
        <el-table-column label="权重" width="90" align="center">
          <template #default="{ row }">{{ row.featured ? row.featuredWeight : '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <template v-if="!row.featured">
              <el-button link type="success" size="small" @click="openFeatured(row)">设为精选</el-button>
            </template>
            <template v-else>
              <el-button link type="primary" size="small" @click="openFeatured(row)">编辑</el-button>
              <el-button link type="info" size="small" @click="cancelFeatured(row)">取消</el-button>
            </template>
          </template>
        </el-table-column>
      </el-table>
      <div class="flex justify-end mt-4">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="pageSize"
          :total="filteredList.length"
          :page-sizes="[10, 20]"
          layout="total, prev, pager, next"
          background
        />
      </div>
    </div>

    <el-dialog v-model="dialogVisible" :title="form.featured ? '编辑精选' : '设为精选'" width="460px">
      <el-form label-width="80px">
        <el-form-item label="展示位">
          <el-radio-group v-model="form.position">
            <el-radio label="HOME">首页轮播</el-radio>
            <el-radio label="DETAIL">详情精华区</el-radio>
            <el-radio label="ALL">全部位置</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="排序权重">
          <el-input-number v-model="form.weight" :min="1" :max="999" />
          <span class="text-xs text-gray-400 ml-2">数值越大越靠前</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="submitFeatured">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { useReview, REVIEW_TAGS } from '@/composables/useReview'
import { loadAttractions } from '@/utils/attractions'

const {
  reviews,
  getQualityScore,
  setFeatured
} = useReview()

const attractions = loadAttractions()
const filterAttraction = ref<number | undefined>(undefined)
const filterFeatured = ref<boolean | ''>('')
const filterTag = ref('')
const page = ref(1)
const pageSize = ref(10)

const filteredList = computed(() => {
  return reviews.value
    .filter((r) => r.status === 'APPROVED')
    .filter((r) => !filterAttraction.value || r.attractionId === filterAttraction.value)
    .filter((r) => filterFeatured.value === '' || r.featured === filterFeatured.value)
    .filter((r) => !filterTag.value || (r.tags || []).includes(filterTag.value))
    .sort((a, b) => getQualityScore(b.id) - getQualityScore(a.id))
})

const pagedList = computed(() => {
  const start = (page.value - 1) * pageSize.value
  return filteredList.value.slice(start, start + pageSize.value)
})

const loadData = () => {
  page.value = 1
}
const onReset = () => {
  filterAttraction.value = undefined
  filterFeatured.value = ''
  filterTag.value = ''
  loadData()
}

const dialogVisible = ref(false)
const form = ref({ id: 0, featured: false, position: 'DETAIL' as 'HOME' | 'DETAIL' | 'ALL', weight: 100 })

const openFeatured = (row: any) => {
  form.value = {
    id: row.id,
    featured: row.featured,
    position: row.featuredPosition || 'DETAIL',
    weight: row.featuredWeight || 100
  }
  dialogVisible.value = true
}

const submitFeatured = () => {
  const r = setFeatured(form.value.id, true, form.value.weight, form.value.position)
  if (r.success) ElMessage.success(r.message)
  else ElMessage.warning(r.message)
  dialogVisible.value = false
}

const cancelFeatured = (row: any) => {
  setFeatured(row.id, false)
  ElMessage.success('已取消精选')
}

const qualityType = (score: number) => {
  if (score >= 80) return 'success'
  if (score >= 60) return 'warning'
  return 'info'
}
const positionLabel = (p: string) => {
  if (p === 'HOME') return '首页'
  if (p === 'ALL') return '全部'
  return '详情'
}

onMounted(loadData)
</script>
