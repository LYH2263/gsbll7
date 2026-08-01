import { ref } from 'vue'
import { getStorage } from '@/utils/storage'

export interface Attraction {
  id: number
  name: string
  region: string
  description: string
  price: number
  openTime: string
  rating: number
  commentCount: number
  mainImage: string
  images: string[]
}

// Real Huangshan Data Simulation
const defaultAttractions: Attraction[] = [
  {
    id: 1,
    name: '迎客松',
    region: '玉屏景区',
    description: '位于玉屏楼左侧，倚青狮石破石而生，高10米，胸径0.64米，树龄至少已有800年，一侧枝桠伸出，如人伸出一只臂膀欢迎远道而来的客人，另一只手优雅地斜插在裤兜里，雍容大度，姿态优美。',
    price: 190,
    openTime: '06:00 - 17:30',
    rating: 5.0,
    commentCount: 1245,
    mainImage: 'https://images.unsplash.com/photo-1505765050516-f72dcac9c60e?ixlib=rb-1.2.1&auto=format&fit=crop&w=800&q=80',
    images: [
      'https://images.unsplash.com/photo-1506748686214-e9df14d4d9d0?ixlib=rb-1.2.1&auto=format&fit=crop&w=400&q=80',
      'https://images.unsplash.com/photo-1470071459604-3b5ec3a7fe05?ixlib=rb-1.2.1&auto=format&fit=crop&w=400&q=80'
    ]
  },
  {
    id: 2,
    name: '西海大峡谷',
    region: '西海景区',
    description: '因谷中有白云溪，又称“白云谷”。此谷是由近旁的石柱峰、石床峰，右前方的薄刀峰、飞来石，对面的排云亭、丹霞峰、松林峰和左前方的九龙峰、云外峰等奇峰怪石所围成的空间。',
    price: 0,
    openTime: '08:00 - 16:30',
    rating: 4.9,
    commentCount: 890,
    mainImage: 'https://images.unsplash.com/photo-1470071459604-3b5ec3a7fe05?ixlib=rb-1.2.1&auto=format&fit=crop&w=800&q=80',
    images: [
      'https://images.unsplash.com/photo-1506748686214-e9df14d4d9d0?ixlib=rb-1.2.1&auto=format&fit=crop&w=400&q=80',
      'https://images.unsplash.com/photo-1470071459604-3b5ec3a7fe05?ixlib=rb-1.2.1&auto=format&fit=crop&w=400&q=80'
    ]
  },
  {
    id: 3,
    name: '光明顶',
    region: '天海景区',
    description: '黄山第二高峰，海拔1860米。这里高旷开阔，日光照射久长，故名。顶上平坦而高旷，可观东海奇景、西海群峰，炼丹、天都、莲花、玉屏、鳌鱼诸峰尽收眼底。',
    price: 0,
    openTime: '全天开放',
    rating: 4.8,
    commentCount: 2100,
    mainImage: 'https://images.unsplash.com/photo-1506748686214-e9df14d4d9d0?ixlib=rb-1.2.1&auto=format&fit=crop&w=800&q=80',
    images: [
      'https://images.unsplash.com/photo-1506748686214-e9df14d4d9d0?ixlib=rb-1.2.1&auto=format&fit=crop&w=400&q=80'
    ]
  },
  {
    id: 4,
    name: '宏村',
    region: '周边景点',
    description: '宏村有“画里乡村”之称，截至2014年，全镇完好保存明清民居140余幢，主要景点有：南湖春晓，书院诵读，月沼风荷，牛肠水圳，双溪映碧，亭前古树，雷岗夕照等。',
    price: 104,
    openTime: '07:30 - 17:30',
    rating: 4.7,
    commentCount: 3400,
    mainImage: 'https://images.unsplash.com/photo-1599571234909-29ed5d1321d6?ixlib=rb-1.2.1&auto=format&fit=crop&w=800&q=80',
    images: []
  },
  {
    id: 5,
    name: '莲花峰',
    region: '玉屏景区',
    description: '黄山最高峰，海拔1864.8米。峻峭高耸，气势雄伟。因主峰突兀，小峰簇拥，俨若新莲初开，仰天怒放，故名“莲花峰”。',
    price: 0,
    openTime: '07:00 - 16:00',
    rating: 4.9,
    commentCount: 560,
    mainImage: 'https://images.unsplash.com/photo-1505765050516-f72dcac9c60e?ixlib=rb-1.2.1&auto=format&fit=crop&w=800&q=80',
    images: [
      'https://images.unsplash.com/photo-1505765050516-f72dcac9c60e?ixlib=rb-1.2.1&auto=format&fit=crop&w=400&q=80'
    ]
  }
]

export function useAttractions() {
  const attractions = ref<Attraction[]>([...defaultAttractions])

  // Load attractions from localStorage if available (sync with admin)
  const loadAttractions = () => {
    const stored = getStorage<any[] | null>('attractions_data', null)
    if (stored) {
      // Map stored attractions to preserve missing fields from default mocks if ID matches,
      // or provide defaults for new ones.
      attractions.value = stored.map((sa: any) => {
        const existing = defaultAttractions.find(a => a.id === sa.id)
        return {
          ...sa,
          rating: existing?.rating || 5.0,
          commentCount: existing?.commentCount || 0,
          images: existing?.images || (sa.mainImage ? [sa.mainImage] : [])
        }
      })
    }
  }

  const getAttractionById = (id: number): Attraction | undefined => {
    return attractions.value.find(a => a.id === id)
  }

  loadAttractions()

  return {
    attractions,
    loadAttractions,
    getAttractionById
  }
}
