<template>
  <div class="index-page">
    <app-head />

    <app-body>
      <div class="index-wrap">
        <!-- Search bar -->
        <section class="search-row">
          <div class="searchbar">
            <input
                v-model.trim="keyword"
                placeholder="Search  Computer Sci"
                @keyup.enter="onSearch"
            />
            <button class="searchbtn" @click="onSearch" aria-label="search">🔍</button>
          </div>
        </section>

        <!-- Category tiles -->
        <section class="cats">
          <button
              v-for="c in cats"
              :key="c.key"
              class="cat"
              @click="goCategory(c)"
          >
            <span class="cat-icon">
              <img :src="c.img" :alt="c.label" />
            </span>
            <span class="cat-text">{{ c.label }}</span>
          </button>
        </section>

        <!-- You May Like -->
        <h3 class="section-title">You May Like</h3>

        <section class="cards">
          <article
              v-for="(idle, index) in idleList"
              :key="idle.id || index"
              class="card"
              @click="toDetails(idle)"
          >
            <el-image class="cover" :src="idle.imgUrl" fit="cover">
              <template #error>
                <div class="image-slot"><i class="el-icon-picture-outline"></i>无图</div>
              </template>
            </el-image>

            <!-- 心形按钮：放在图片后、z-index 更高 -->
            <button
                class="heart"
                :class="{ 'is-liked': isLiked(idle) }"
                @click.stop="toggleWishlist(idle)"
                :aria-pressed="isLiked(idle)"
                aria-label="wishlist"
            >
              {{ isLiked(idle) ? '♥' : '♡' }}
            </button>

            <div class="price">NZ$ {{ formatPrice(idle.idlePrice) }}</div>
            <div class="name">{{ idle.idleName || 'Item name' }}</div>
          </article>
        </section>

        <!-- Pagination -->
        <div class="pager">
          <el-pagination
              background
              :page-size="8"
              layout="prev, pager, next, jumper"
              :current-page.sync="currentPage"
              :total="totalItem"
              :title="isAuthed() ? '' : '請先登入'"
              @current-change="handleCurrentChange"
          />
        </div>
      </div>

      <app-foot />
    </app-body>
  </div>
</template>

<script>
import AppHead from '../common/AppHeader.vue'
import AppBody from '../common/AppPageBody.vue'
import AppFoot from '../common/AppFoot.vue'
import IUniv    from '../../assets/book.png'
import ITech    from '../../assets/computer.png'
import IClothes from '../../assets/hood.png'
import ISports  from '../../assets/sports.png'
import ILiving  from '../../assets/sofa.png'
import IOther   from '../../assets/application.png'
import { startGoogleOAuth } from '@/utils/googleAuth'

export default {
  name: 'index',
  components: { AppHead, AppBody, AppFoot },
  data () {
    return {
      labelName: '0',         // 類別（0=全部）
      idleList: [],
      currentPage: 1,
      totalItem: 0,
      keyword: '',
      likedMap: {},
      favIdByIdle: {},
      // 依你的實際路徑/代碼調整 value
      cats: [
        { key: 'univ',    label: 'University', value: '1', img: IUniv },
        { key: 'tech',    label: 'Tech',       value: '2', img: ITech },
        { key: 'clothes', label: 'Clothes',    value: '3', img: IClothes },
        { key: 'sports',  label: 'Sports',     value: '4', img: ISports },
        { key: 'living',  label: 'Living',     value: '5', img: ILiving },
        { key: 'other',   label: 'Other',      value: '6', img: IOther}
      ]
    }
  },
  created () {
    this.syncFromRoute()
    this.findIdleTiem(this.currentPage)
  },
  watch: {
    '$route.query' () {
      this.syncFromRoute()
      this.findIdleTiem(this.currentPage)
    }
  },
  async mounted() {
    // 进页面先拉我的喜欢列表，构建 likedMap
    await this.initFavorites();
  },
  methods: {
    onSearch () {
      if (!this.keyword) return
      this.$router.push({ path: '/search', query: { q: this.keyword } })
    },
    goCategory (c) {
      this.labelName = String(c.value)
      this.handleClick()
    },
    formatPrice (p) {
      const n = Number(p || 0)
      return n.toFixed(2)
    },

    // ===== 資料讀取，沿用你原本的 API 命名 =====
    syncFromRoute () {
      this.currentPage = Number(this.$route.query.page || 1)
      this.labelName = (this.$route.query.labelName !== undefined)
          ? String(this.$route.query.labelName)
          : '0'
    },
    findIdleTiem (page) {
      const loading = this.$loading({
        lock: true, text: 'Loading', spinner: 'el-icon-loading', background: 'rgba(0,0,0,0)'
      })

      const labelNum = Number(this.labelName || 0)
      const isAll = !(isFinite(labelNum) && labelNum > 0)
      const api = isAll ? this.$api.findIdleTiem : this.$api.findIdleTiemByLable
      const params = isAll ? { page, nums: 8 } : { idleLabel: labelNum, page, nums: 8 }

      api(params).then(res => {
        const data = (res && res.data) ? res.data : res
        const list = (data && Array.isArray(data.list)) ? data.list : []
        this.idleList = list.map(it => {
          let pictures = []
          try { pictures = JSON.parse(it.pictureList || '[]') } catch (e) {}
          const timeStr = it.releaseTime
              ? (it.releaseTime.substring(0, 10) + ' ' + it.releaseTime.substring(11, 19))
              : ''
          return {
            ...it,
            timeStr,
            imgUrl: pictures[0] || '',
            user: it.user || {}
          }
        })
        this.totalItem = Number((data && data.count) || 0)
      }).catch(e => {
        console.log(e)
        this.idleList = []
        this.totalItem = 0
      }).finally(() => loading.close())
    },
    handleClick () {
      const q = { page: 1 }
      if (Number(this.labelName) > 0) q.labelName = this.labelName
      this.$router.replace({ query: q })
    },
    handleCurrentChange (val) {
      const q = { page: val }
      if (Number(this.labelName) > 0) q.labelName = this.labelName
      this.$router.replace({ query: q })
    },
    toDetails (idle) {
      this.$router.push({ path: '/details', query: { id: idle.id } })
    },

    async initFavorites() {
      try {
        const res = await this.$api.getMyFavorite({});
        var list;
        if (res && res.data && res.data.data) list = res.data.data;
        else if (res && res.data) list = res.data;
        else list = res || [];

        var liked = {};
        var mapFav = {};
        list.forEach(function (it) {
          // Favorite 記錄本身的主鍵
          var favoriteId = it && it.id;
          // 這條收藏對應的商品 id
          var idleId = it ? (it.idleId != null ? it.idleId : it.id) : null;
          if (idleId != null) {
            liked[idleId] = true;
            if (favoriteId != null) mapFav[idleId] = favoriteId;
          }
        });

        this.likedMap = liked;
        this.favIdByIdle = mapFav;
      } catch (e) {
        // 未登入也可能進來，這裡不用彈錯
        console.error(e);
      }
    },

    isLiked(idle) {
      var id = (idle && (idle.id != null ? idle.id : idle.idleId));
      return !!(this.likedMap && this.likedMap[id]);
    },

    isAuthed() {
      // 讀 localStorage['user']，解析是否存在
      try {
        var raw = localStorage.getItem('user');
        if (!raw) return false;
        var obj = JSON.parse(raw);
        return !!obj;
      } catch (e) {
        return false;
      }
    },

      startGoogleSignIn(back) {
          const target = back || (this.$route && this.$route.fullPath) || '/'
          startGoogleOAuth(target)
      },


      _getCode(res) {
      if (!res) return 0;

      // 1) 已解包：{status_code, code, message/msg, data...}
      if (typeof res.status_code !== 'undefined') return res.status_code;
      if (typeof res.code !== 'undefined') return res.code;

      // 2) Axios 樣式：{ data: {...}, status }
      if (res.data) {
        if (typeof res.data.status_code !== 'undefined') return res.data.status_code;
        if (typeof res.data.code !== 'undefined') return res.data.code;
      }
      if (typeof res.status !== 'undefined') return res.status;

      return 0;
    },
    _getMsg(res, fallback) {
      if (!res) return fallback || '';
      if (res.message) return res.message;
      if (res.msg) return res.msg;
      if (res.data && (res.data.message || res.data.msg)) return res.data.message || res.data.msg;
      return fallback || '';
    },

    async toggleWishlist(idle) {
      // 0) 取 id
      var idleId = (idle && idle.id != null) ? idle.id : (idle && idle.idleId != null ? idle.idleId : null);
      if (idleId == null) {
        this.$message && this.$message.warning && this.$message.warning('Item without an ID');
        return;
      }

      // 1) 登入檢查
      if (!this.isAuthed || !this.isAuthed()) {
          if (this.$message && this.$message.warning) this.$message.warning('Please login with your Google account.'); else alert('Please login with your Google account.');
        var back = (this.$route && this.$route.fullPath) ? this.$route.fullPath : '/';
          this.startGoogleSignIn(back);
        return;
      }

      // 2) 狀態/回滾快照
      var wasLiked = !!(this.likedMap && this.likedMap[idleId]);
      var prevLiked  = this.likedMap    ? Object.assign({}, this.likedMap)    : {};
      var prevFavMap = this.favIdByIdle ? Object.assign({}, this.favIdByIdle) : {};

      try {
        if (wasLiked) {
          // —— 取消喜歡 ——
          var favoriteId = this.favIdByIdle ? this.favIdByIdle[idleId] : null;
          if (favoriteId == null && typeof this.initFavorites === 'function') {
            await this.initFavorites();
            favoriteId = this.favIdByIdle ? this.favIdByIdle[idleId] : null;
          }
          if (favoriteId == null) throw new Error('No corresponding Favorite record found');

          // 樂觀更新
          var next = Object.assign({}, this.likedMap || {}); delete next[idleId]; this.likedMap = next;
          var nextFav = Object.assign({}, this.favIdByIdle || {}); delete nextFav[idleId]; this.favIdByIdle = nextFav;

          if (!this.$api || typeof this.$api.deleteFavorite !== 'function') throw new Error('Interface not registered：deleteFavorite');
          var res = await this.$api.deleteFavorite({ id: favoriteId });

          var code = this._getCode(res);
          if (!(code === 1 || code === 200 || code === 204)) {
            throw new Error(this._getMsg(res, 'Remove Fail'));
          }
          this.$message && this.$message.success && this.$message.success('Remove From Your Favorites');

        } else {
          // —— 加入喜歡 ——
          var liked2 = Object.assign({}, this.likedMap || {}); liked2[idleId] = true; this.likedMap = liked2;

          if (!this.$api || typeof this.$api.addFavorite !== 'function') throw new Error('Interface not registered：addFavorite');
          var res2 = await this.$api.addFavorite({ idleId: idleId });

          var code2 = this._getCode(res2);
          // 成功容忍 1 / 200 / 201
          if (!(code2 === 1 || code2 === 200 || code2 === 201)) {
            throw new Error(this._getMsg(res2, 'Add Fail'));
          }

          if (typeof this.initFavorites === 'function') await this.initFavorites();
          this.$message && this.$message.success && this.$message.success('Add to Your Favorites');
        }
      } catch (e) {
        // 回滾
        this.likedMap = prevLiked;
        this.favIdByIdle = prevFavMap;

        var status = e && e.response ? e.response.status : 0;
        var msg = this._getMsg(e && e.response && e.response.data ? e.response.data : e, e && e.message);

        if (status === 401 || /未登錄|未登录|請先登入|請先登录|not\s*login/i.test(msg || '')) {
          var back2 = (this.$route && this.$route.fullPath) ? this.$route.fullPath : '/';
            this.startGoogleSignIn(back2);
          return;
        }

        this.$message && this.$message.error ? this.$message.error(msg || 'please try again later') : alert(msg || 'please try again later');
        console.error(e);
      }
    }

  }
}

</script>

<style scoped>
:root { --nav: #0c1240; --accent: #0c1240; --line: #27a5ff; --muted: #e5e7eb; }

.index-wrap {
    background: #fff;
    padding-bottom: clamp(24px, 6vw, 48px);
}

/* Search */
.search-row {
    display: flex;
    justify-content: center;
    margin-top: clamp(12px, 3vw, 18px);
    padding: 0 clamp(16px, 4vw, 32px);
}
.searchbar {
    display: flex;
    width: min(640px, 100%);
    background: #fff;
    border: 1px solid #d9dee7;
    border-radius: 9999px;
    box-shadow: 0 2px 10px rgba(15,23,42,.08);
    overflow: hidden;
}
.searchbar input {
    flex: 1;
    padding: clamp(12px, 3vw, 16px) clamp(16px, 4vw, 20px);
    border: 0;
    outline: none;
    font-size: clamp(14px, 1.4vw + 12px, 18px);
}
.searchbtn {
    width: clamp(52px, 6vw, 64px);
    border: 0;
    background: #fff;
    cursor: pointer;
    font-size: clamp(20px, 2vw + 16px, 26px);
    transition: background .2s ease;
}

.searchbtn:hover { background: #f3f4f6; }

/* Categories */
.cats {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(148px, 1fr));
    gap: clamp(12px, 3vw, 20px);
    padding: clamp(16px, 4vw, 28px) clamp(16px, 5vw, 32px);
}
.cat {
    background: var(--nav);
    color: #fff;
    border-radius: clamp(14px, 3vw, 18px);
    min-height: clamp(92px, 20vw, 120px);
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    box-shadow: 0 6px 16px rgba(12, 18, 64, .15);
    border: 2px solid rgba(255,255,255,.08);
    padding: clamp(12px, 3vw, 18px) clamp(10px, 3vw, 16px);
}
.cat:hover { transform: translateY(-2px); transition: transform .15s ease; }
.cat-icon { display: grid; place-items: center; margin-bottom: clamp(6px, 1.5vw, 10px); }
.cat-icon img { width: clamp(32px, 4vw, 42px); height: clamp(32px, 4vw, 42px); object-fit: contain; filter: invert(1); }
.cat-text { font-size: clamp(14px, 1.5vw + 10px, 16px); letter-spacing: .02em; }

/* Section title */
.section-title {
    font-weight: 700;
    margin: clamp(12px, 3vw, 18px) clamp(16px, 5vw, 32px) clamp(6px, 2vw, 12px);
    font-size: clamp(18px, 1.8vw + 14px, 24px);
}

/* Cards */
.cards {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
    gap: clamp(18px, 4vw, 28px);
    padding: clamp(12px, 3vw, 18px) clamp(16px, 5vw, 32px) clamp(24px, 6vw, 40px);
}

.card {
  position: relative;
    background: #fff;
    border-radius: clamp(14px, 3vw, 18px);
    border: 5px solid #d6dee5;
    padding: clamp(12px, 3vw, 16px);
    min-height: clamp(220px, 58vw, 300px);
    cursor: pointer;
    transition: transform .2s ease, box-shadow .2s ease;
}
.card:hover {
    transform: translateY(-4px);
    box-shadow: 0 18px 35px rgba(15, 23, 42, 0.12);
}
.cover {
    width: 100%;
    height: clamp(140px, 48vw, 190px);
    border-radius: clamp(10px, 2.5vw, 14px);
    background: #f9fafb;
}

.heart {
  position: absolute;
    top: clamp(10px, 2.5vw, 14px);
    right: clamp(12px, 3vw, 18px);
    background: #fff;
  border: 0;
    font-size: clamp(18px, 2vw + 14px, 22px);
  cursor: pointer;
  transition: transform .12s ease;
    border-radius: 50%;
    width: clamp(32px, 5vw, 38px);
    height: clamp(32px, 5vw, 38px);
    display: grid;
    place-items: center;
}
.heart:hover { transform: scale(1.06); }
.heart.is-liked {
    color: #e0245e;
    background: #fff;
}
.price {
    position: absolute;
    left: clamp(16px, 4vw, 22px);
    top: calc(100% - clamp(92px, 28vw, 124px));
    background: rgba(238, 240, 243, 0.92);
    border-radius: 9999px;
    padding: clamp(4px, 1.2vw, 6px) clamp(10px, 2.6vw, 14px);
    font-size: clamp(12px, 1.2vw + 10px, 14px);
    color: #111827;
}
.name {
    position: absolute;
    left: clamp(12px, 3vw, 18px);
    right: clamp(12px, 3vw, 18px);
    bottom: clamp(12px, 3vw, 18px);
    background: var(--nav);
    color: #fff;
    border-radius: clamp(8px, 2.4vw, 12px);
    padding: clamp(8px, 2.5vw, 12px) clamp(12px, 3vw, 18px);
    font-weight: 600;
    font-size: clamp(14px, 1.4vw + 11px, 16px);
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
}

/* Pagination */
.pager { display: flex; justify-content: center; padding: clamp(12px, 3vw, 18px) 0 clamp(24px, 6vw, 32px); }

/* Responsive */
@media (max-width: 960px) {
    .cards {
        grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
    }
}

@media (max-width: 720px) {
    .cats {
        grid-template-columns: repeat(auto-fit, minmax(140px, 1fr));
    }
}

@media (max-width: 580px) {
    .cards {
        grid-template-columns: 1fr;
    }

    .price {
        top: calc(100% - clamp(112px, 36vw, 140px));
    }
}

@media (max-width: 420px) {
    .search-row {
        padding: 0 clamp(12px, 6vw, 18px);
    }

    .cats {
        gap: clamp(12px, 5vw, 18px);
    }

    .cat {
        min-height: clamp(88px, 24vw, 110px);
    }

    .heart {
        top: clamp(10px, 5vw, 14px);
        right: clamp(10px, 5vw, 14px);
    }
}
</style>
