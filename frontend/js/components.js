/* ============================================================
   components.js — 各功能页面组件（Vue3 全局组件，挂载到 window.Pages）
   页面：登录 / 主页 / 商品 / 视频社区 / 订单
   悬浮：领券、签到积分（全站可见）
   ============================================================ */
(function (global) {
  const P = {};

  // ============ 登录 / 注册页（背景视频：login-bg.mp4） ============
  P.Login = {
    template: `
      <div class="login-page">
        <!-- 登录页视频背景：替换视频改 assets/video/login-bg.mp4 -->
        <video class="login-video" src="assets/video/login-bg.mp4" autoplay loop muted playsinline></video>
        <div class="login-overlay"></div>
        <!-- 底部白粉渐变填充：盖住视频自带的黑色地面 -->
        <div class="login-bottom-fill"></div>

        <div class="card glass">
          <div class="brand">
            <div class="mark">✦</div>
            <h1>星幻谷子</h1>
            <p>STAR  GOODS</p>
          </div>
          <div class="form-side">
            <div class="tabs">
              <button :class="{active:mode==='login'}" @click="mode='login'">登录</button>
              <button :class="{active:mode==='reg'}" @click="mode='reg'">注册</button>
            </div>
            <div class="field-row">
              <div class="field">
                <label>账号</label>
                <input v-model="form.username" placeholder="请输入用户名" @keyup.enter="submit">
              </div>
              <div class="field">
                <label>密码</label>
                <input v-model="form.password" type="password" placeholder="请输入密码" @keyup.enter="submit">
              </div>
            </div>
            <div class="field-row">
              <div class="field">
                <label>手机号 <span class="code-label-tip">（验证码登录/注册用）</span></label>
                <input v-model="form.phone" placeholder="请输入手机号" maxlength="11" @keyup.enter="submit">
              </div>
              <div class="field">
                <label>验证码 <span class="code-label-tip">（看后端控制台）</span></label>
                <div class="code-row">
                  <input v-model="form.code" placeholder="6位验证码" maxlength="6" @keyup.enter="submit">
                  <button class="code-send" :disabled="cooldown > 0 || sending" @click="sendCode">{{ cooldown > 0 ? cooldown + 's' : '发送验证码' }}</button>
                </div>
              </div>
            </div>
            <div class="btn-row">
              <button class="btn" @click="submit" :disabled="loading">{{loading?'处理中...':(mode==='login'?'进入星幻':'注册并进入')}}</button>
              <div class="switch">
                <span v-if="mode==='login'">还没有账号？<a @click="mode='reg'">立即注册</a></span>
                <span v-else>已有账号？<a @click="mode='login'">去登录</a></span>
              </div>
            </div>
          </div>
        </div>
        <div class="login-tip">
          <div>欢迎来到 <b>星幻谷子</b> ✦ 你的二次元周边小站</div>
          <div>登录即可购物、领券、签到攒积分</div>
        </div>
      </div>`,
    data() {
      return { mode: 'login', loading: false, sending: false, cooldown: 0, timer: null,
               form: { username: '', password: '', phone: '', code: '' } };
    },
    beforeUnmount() {
      if (this.timer) clearInterval(this.timer);
    },
    methods: {
      async sendCode() {
        const phone = (this.form.phone || '').trim();
        if (!/^1\d{10}$/.test(phone)) return this.$toast('请填写正确的 11 位手机号', 'err');
        if (this.cooldown > 0 || this.sending) return;
        this.sending = true;
        try {
          await API.sendCode(phone);
          this.$toast('验证码已生成，请看后端控制台', 'ok');
          this.cooldown = 60;
          this.timer = setInterval(() => {
            this.cooldown--;
            if (this.cooldown <= 0) {
              clearInterval(this.timer);
              this.timer = null;
              this.cooldown = 0;
            }
          }, 1000);
        } catch (e) {
          this.$toast(e.message || '发送失败', 'err');
        } finally {
          this.sending = false;
        }
      },
      async submit() {
        const f = this.form;
        const byCode = !!(f.code && f.code.trim());
        if (byCode && !/^1\d{10}$/.test((f.phone || '').trim())) {
          return this.$toast('验证码登录要填手机号', 'err');
        }
        if (this.mode === 'reg' && (!f.username || !f.password)) {
          return this.$toast('注册请填写账号和密码', 'err');
        }
        if (!byCode && (!f.username || !f.password)) {
          return this.$toast('请填写账号和密码', 'err');
        }
        if (this.mode === 'reg' && (f.phone || '').trim() && !byCode) {
          return this.$toast('填了手机号请先发送验证码', 'err');
        }
        this.loading = true;
        try {
          let res;
          let nickname = f.username;
          if (this.mode === 'reg') {
            // 注册会消费验证码，注册完用账号+密码登录，不重复用同一个码
            await API.register(f.username, f.password, f.phone || null, f.code || null);
            res = await API.login(f.username, f.password);
          } else if (byCode) {
            res = await API.login(null, null, f.phone.trim(), f.code.trim());
            nickname = (res.user && (res.user.username || res.user.phone)) || f.phone.trim();
          } else {
            res = await API.login(f.username, f.password);
          }
          localStorage.setItem('sg_token', res.token);
          localStorage.setItem('sg_user', nickname);
          // 保存角色：1买家 2商家 3管理员（决定顶部显示哪些入口）
          localStorage.setItem('sg_role', String((res.user && res.user.role) || 1));
          if (res.user && res.user.id) localStorage.setItem('sg_uid', String(res.user.id));
          this.$toast('欢迎，' + nickname + '！', 'ok');
          this.$router.push('/home');
        } catch (e) {
          this.$toast(e.message || '登录失败', 'err');
        } finally {
          this.loading = false;
        }
      }
    }
  };

  // ============ 主页（新品上新 + 贴图占位） ============
  P.Home = {
    template: `
      <div class="container page">
        <!-- 顶部大 Banner：文字/字体/模块大小不变，背景换成 3 张轮播图 -->
        <div class="hero glass">
          <div v-for="(s,i) in slides" :key="i" class="hero-slide"
               :class="{active:i===currentSlide}" :style="{backgroundImage:'url('+s+')'}"></div>
          <div class="hero-shade"></div>
          <button class="hero-arrow prev" @click="prev">‹</button>
          <button class="hero-arrow next" @click="next">›</button>
          <div class="hero-in">
            <span class="tag">✦ NEW ARRIVAL 新品企划</span>
            <h2>把喜欢的<em>角色</em><br>带回你的星球</h2>
            <p>吧唧、立牌、色纸、棉花娃娃…… 全网热门谷子持续上新，登录即享新人专属优惠券与签到积分。</p>
            <button class="btn" @click="$router.push('/goods')">探索新品 →</button>
          </div>
          <div class="hero-dots">
            <button v-for="(s,i) in slides" :key="i" :class="{active:i===currentSlide}" @click="currentSlide=i"></button>
          </div>
        </div>

        <!-- 主页横幅图：三帧快速切换实现眨眼（睁眼→半闭→全闭→半闭→睁眼） -->
        <img class="banner-img" :src="bannerFrames[bannerFrame]" alt="主页横幅">

        <div class="quick">
          <div class="q glass" @click="$router.push('/goods')">
            <div class="e">🛍️</div><div class="t">逛商品</div><div class="d">按分类发现好物</div>
          </div>
          <div class="q glass" @click="$emit('open-coupon')">
            <div class="e">🎟️</div><div class="t">领优惠券</div><div class="d">每日好券等你拿</div>
          </div>
          <div class="q glass" @click="$emit('open-sign')">
            <div class="e">⭐</div><div class="t">签到积分</div><div class="d">连续签到有奖励</div>
          </div>
          <div class="q glass" @click="$router.push('/video')">
            <div class="e">🎬</div><div class="t">视频社区</div><div class="d">看开箱·发安利</div>
          </div>
        </div>

        <div class="page-head section-title">新品上新</div>
        <div class="grid" style="margin-top:16px">
          <div class="card-g glass" v-for="g in news" :key="g.id" @click="$router.push('/goods/'+g.id)">
            <div class="thumb">
              <span class="badge tag">NEW</span>
              <img v-if="goodsCover(g)" :src="goodsCover(g)" :alt="g.goodsName">
              <span v-else>🎎</span>
            </div>
            <div class="info">
              <div class="nm">{{g.goodsName}}</div>
              <div class="price"><small>¥</small>{{g.minPrice}}</div>
            </div>
          </div>
        </div>
        <div class="empty" v-if="!news.length">暂无上新商品，快去后台添加吧～</div>
      </div>`,
    data() {
      return {
        news: [],
        slides: ['assets/img/slide1.jpg', 'assets/img/slide2.jpg', 'assets/img/slide3.jpg'],
        currentSlide: 0,
        timer: null,
        // 眨眼三帧：0 睁眼 / 1 半闭 / 2 全闭
        bannerFrames: [
          'assets/img/banner-blink-open.png?v=20261211a',
          'assets/img/banner-blink-half.png?v=20261211a',
          'assets/img/banner-blink-closed.png?v=20261211a'
        ],
        bannerFrame: 0,
        blinkTimer: null,
        blinkSteps: null,
        blinkBurst: 0
      };
    },
    mounted() {
      API.goodsList({ page: 1, size: 8 }).then(d => { this.news = d.records; }).catch(() => {});
      this.timer = setInterval(() => { this.currentSlide = (this.currentSlide + 1) % this.slides.length; }, 3500);
      // 每隔 3~6 秒随机眨一次眼
      this.scheduleBlink();
    },
    beforeUnmount() {
      clearInterval(this.timer);
      clearTimeout(this.blinkTimer);
      if (this.blinkSteps) clearTimeout(this.blinkSteps);
    },
    methods: {
      prev() { this.currentSlide = (this.currentSlide - 1 + this.slides.length) % this.slides.length; },
      next() { this.currentSlide = (this.currentSlide + 1) % this.slides.length; },
      scheduleBlink() {
        // 人清醒时平均每 2~4.5 秒眨一次
        const delay = 1800 + Math.random() * 2700;
        this.blinkTimer = setTimeout(() => { this.blinkBurst = 0; this.blink(); this.scheduleBlink(); }, delay);
      },
      blink() {
        if (this.blinkSteps) return;
        // 一次自然眨眼 ≈ 150ms：闭合快、闭住短、睁开快
        const steps = [
          { frame: 1, ms: 45 }, // 半闭
          { frame: 2, ms: 50 }, // 全闭（短暂闭住）
          { frame: 1, ms: 35 }, // 半闭回睁
          { frame: 0, ms: 0 }   // 睁眼
        ];
        let i = 0;
        const run = () => {
          if (i >= steps.length) {
            this.blinkSteps = null;
            // 真人偶尔会连眨两下（约 20%），只连一次
            if (this.blinkBurst === 0 && Math.random() < 0.2) {
              this.blinkBurst = 1;
              this.blinkSteps = setTimeout(() => {
                this.blinkSteps = null;
                this.blink(); // blinkBurst 保持 1，第二下结束后不再连眨
              }, 140);
            }
            return;
          }
          this.bannerFrame = steps[i].frame;
          const ms = steps[i].ms;
          i++;
          this.blinkSteps = setTimeout(run, ms);
        };
        run();
      }
    }
  };

  // ============ 商品页（分类切换 + 商品页视频横幅 + 购买详情） ============
  P.Goods = {
    template: `
      <div class="container page">
        <!-- 商品页视频横幅：高度 320px，object-position 聚焦人物上半身，不遮挡商品卡片 -->
        <div class="shop-video-wrap">
          <video class="shop-video" src="assets/video/goods-show.mp4" autoplay loop muted playsinline></video>
          <div class="cap">谷子放映室 <small>✦ 沉浸逛谷 · 每日上新不停</small></div>
        </div>

        <div class="goods-layout">
          <!-- 左侧分类 -->
          <aside class="cat-panel glass">
            <h4>商品分类</h4>
            <button class="cat-item all" :class="{active:currentCat===null}" @click="selectCat(null)">全部商品</button>
            <div v-for="c in cats" :key="c.id">
              <button class="cat-item" :class="{active:currentCat===c.id}" @click="selectCat(c.id)">{{c.name}}</button>
              <button v-for="sub in c.children" :key="sub.id" class="cat-item"
                      :class="{active:currentCat===sub.id}" style="padding-left:26px;font-size:13px"
                      @click="selectCat(sub.id)">· {{sub.categoryName}}</button>
            </div>
          </aside>

          <!-- 右侧商品 -->
          <main class="goods-main">
            <div class="page-head" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px">
              <div class="section-title">{{catName}} <span class="muted" style="font-size:13px;font-weight:400">共 {{total}} 件</span></div>
              <input v-model="keyword" @keyup.enter="load" placeholder="搜索商品名…"
                     style="padding:9px 14px;border-radius:10px;background:var(--glass);border:1px solid var(--glass-line);color:#fff;font-size:13px">
            </div>
            <div class="grid" v-if="list.length">
              <div class="card-g glass" v-for="g in list" :key="g.id" @click="openDetail(g)">
                <div class="thumb">
                  <img v-if="goodsCover(g)" :src="goodsCover(g)" :alt="g.goodsName">
                  <span v-else>🎎</span>
                </div>
                <div class="info">
                  <div class="nm">{{g.goodsName}}</div>
                  <div class="price"><small>¥</small>{{g.minPrice}}</div>
                </div>
              </div>
            </div>
            <div class="empty" v-else>该分类暂无商品，去后台添加几件吧～</div>
          </main>
        </div>

        <!-- 商品详情弹窗 -->
        <div class="mask" v-if="detail" @click.self="detail=null">
          <div class="modal" style="width:min(760px,100%)">
            <h3>商品详情 <span class="x" @click="detail=null">×</span></h3>
            <div class="detail-g">
              <img v-if="goodsCover(detail.goods)" class="detail-cover" :src="goodsCover(detail.goods)" :alt="detail.goods.goodsName">
              <div v-else class="ph big-ph">商品大图贴图位</div>
              <div>
                <div class="tag" style="margin-bottom:8px">{{detail.goods.category||'周边'}}</div>
                <h2 style="font-size:20px;margin-bottom:10px">{{detail.goods.goodsName}}</h2>
                <div class="price" style="color:var(--pink);font-size:26px;font-weight:900;margin-bottom:14px">
                  <small style="font-size:14px">¥</small>{{selectedSku?selectedSku.price:detail.goods.minPrice}}</div>
                <div class="muted" style="font-size:13px;margin-bottom:10px">选择规格 / 品相：</div>
                <div class="sku-row" v-for="s in detail.skus" :key="s.id"
                     :class="{active:selectedSku&&selectedSku.id===s.id}" @click="selectedSku=s">
                  <span>{{s.skuCode}} · {{s.conditionLevelId?'品相'+s.conditionLevelId:'现货'}}</span>
                  <span>¥{{s.price}} <span class="muted" style="font-size:11px">库存{{s.stock}}</span></span>
                </div>
                <div class="qty">数量
                  <button @click="qty>1&&qty--">−</button><span>{{qty}}</span><button @click="qty++">+</button>
                </div>
                <button class="btn" style="width:100%" @click="buy">立即购买 · ¥{{totalPrice}}</button>
                <button class="btn ghost" style="width:100%;margin-top:8px" @click="contactSeller">💬 联系卖家</button>
              </div>
            </div>
          </div>
        </div>

        <!-- 收货信息弹窗 -->
        <div class="mask" v-if="checkout" @click.self="checkout=false">
          <div class="modal" style="width:min(440px,100%)">
            <h3>确认订单 <span class="x" @click="checkout=false">×</span></h3>
            <div class="field"><label>收货人</label><input v-model="addr.name"></div>
            <div class="field"><label>手机号</label><input v-model="addr.phone"></div>
            <div class="field"><label>收货地址</label><input v-model="addr.addr"></div>
            <button class="btn" style="width:100%" @click="doOrder" :disabled="ordering">{{ordering?'提交中...':'提交订单'}}</button>
          </div>
        </div>
      </div>`,
    data() {
      return { cats: [], currentCat: null, keyword: '', list: [], total: 0,
               detail: null, selectedSku: null, qty: 1, checkout: false, ordering: false,
               addr: { name: '', phone: '', addr: '' } };
    },
    computed: {
      catName() {
        if (this.currentCat === null) return '全部商品';
        for (const c of this.cats) {
          if (c.id === this.currentCat) return c.name;
          for (const s of c.children) if (s.id === this.currentCat) return s.categoryName;
        }
        return '商品列表';
      },
      totalPrice() {
        if (!this.selectedSku) return '0';
        return (Number(this.selectedSku.price) * this.qty).toFixed(2);
      }
    },
    mounted() {
      API.categories().then(d => { this.cats = d; }).catch(() => {});
      this.load();
      // 若路由带商品 id，直接弹详情
      if (this.$route.params.id) {
        API.goodsDetail(this.$route.params.id).then(d => {
          this.detail = d; this.selectedSku = d.skus[0] || null;
        }).catch(() => {});
      }
    },
    methods: {
      load() {
        const p = { page: 1, size: 40 };
        if (this.currentCat !== null) p.categoryId = this.currentCat;
        if (this.keyword) p.keyword = this.keyword;
        API.goodsList(p).then(d => { this.list = d.records; this.total = d.total; }).catch(() => {});
      },
      selectCat(id) { this.currentCat = id; this.load(); },
      openDetail(g) {
        API.goodsDetail(g.id).then(d => {
          this.detail = d; this.selectedSku = d.skus[0] || null; this.qty = 1;
        }).catch(e => this.$toast(e.message, 'err'));
      },
      buy() {
        if (!this.selectedSku) return this.$toast('请选择规格', 'err');
        this.addr.name = localStorage.getItem('sg_user') || '';
        this.checkout = true;
      },
      async doOrder() {
        if (!this.addr.name || !this.addr.phone || !this.addr.addr) return this.$toast('请填完整收货信息', 'err');
        this.ordering = true;
        try {
          const r = await API.placeOrder({
            items: [{ skuId: this.selectedSku.id, quantity: this.qty }],
            receiverName: this.addr.name, receiverPhone: this.addr.phone, receiverAddress: this.addr.addr
          });
          this.checkout = false; this.detail = null;
          this.$toast('下单成功！订单号 ' + (r.orderNo || r.id || ''), 'ok');
          this.load();
        } catch (e) { this.$toast(e.message || '下单失败', 'err'); }
        finally { this.ordering = false; }
      },
      contactSeller() {
        if (!this.detail) return this.$toast('请先选择商品', 'err');
        if (!localStorage.getItem('sg_token')) return this.$toast('请先登录', 'err');
        API.chatOpen(this.detail.goods.id).then(s => {
          this.detail = null;
          this.$router.push('/chat/' + s.id);
        }).catch(e => this.$toast(e.message, 'err'));
      }
    }
  };

  // ============ 视频社区页 ============
  P.Video = {
    template: `
      <div class="container page">
        <div class="page-head section-title">视频社区 <span class="muted" style="font-size:13px">看开箱 · 发安利</span></div>
        <div class="upload-zone glass">
          <div style="font-size:26px;margin-bottom:8px">🎬</div>
          <div style="font-size:13px;margin-bottom:12px">分享你的开箱视频</div>
          <input v-model="title" placeholder="视频标题" style="padding:9px 12px;border-radius:10px;background:var(--glass);border:1px solid var(--glass-line);color:#fff;font-size:13px;width:min(300px,80%);margin-bottom:12px">
          <div><input type="file" ref="file" accept="video/*" style="font-size:12px;color:var(--txt-dim)"></div>
          <button class="btn sm" style="margin-top:12px" @click="publish" :disabled="busy">{{busy?'上传中...':'发布视频'}}</button>
        </div>
        <div class="video-grid" v-if="list.length">
          <div class="video-card glass" v-for="v in list" :key="v.id">
            <video :src="videoUrl(v.videoUrl)" controls preload="metadata" @play="view(v.id)"></video>
            <div class="vi">
              <div class="vt">{{v.title}}</div>
              <div class="vm"><span>@{{v.username||'匿名'}}</span>
                <span>❤ {{v.likeCount||0}} · ▶ {{v.viewCount||0}}</span></div>
              <button class="btn sm ghost" style="margin-top:10px;width:100%" @click="like(v.id)">❤ 点赞</button>
            </div>
          </div>
        </div>
        <div class="empty" v-else>还没有视频，来发第一个吧～</div>
      </div>`,
    data() { return { list: [], title: '', busy: false }; },
    mounted() { this.load(); },
    methods: {
      videoUrl: p => API.videoUrl(p),
      load() { API.videoList({ page: 1, size: 24 }).then(d => { this.list = d.records; }).catch(() => {}); },
      async publish() {
        const f = this.$refs.file.files[0];
        if (!this.title || !f) return this.$toast('请填标题并选择视频', 'err');
        this.busy = true;
        const fd = new FormData();
        fd.append('title', this.title); fd.append('description', ''); fd.append('file', f);
        try {
          await API.videoPublish(fd);
          this.title = ''; this.$refs.file.value = '';
          this.$toast('发布成功', 'ok'); this.load();
        } catch (e) { this.$toast(e.message, 'err'); }
        finally { this.busy = false; }
      },
      async like(id) {
        try { const r = await API.videoLike(id); this.$toast('已点赞 ❤ ' + r.likeCount, 'ok'); this.load(); }
        catch (e) { this.$toast(e.message, 'err'); }
      },
      view(id) { API.videoView(id).catch(() => {}); }
    }
  };

  // ============ 我的订单页 ============
  P.Orders = {
    template: `
      <div class="container page">
        <div class="page-head section-title">我的订单</div>
        <div v-if="list.length" v-for="o in list" :key="o.id" class="coupon glass" style="cursor:default">
          <div style="display:flex;justify-content:space-between;align-items:center">
            <div>
              <div class="n">订单号：{{o.orderNo||o.id}}</div>
              <div class="m">下单时间 {{o.createdAt}} · 状态 {{statusText(o.status)}}</div>
            </div>
            <div style="font-size:18px;font-weight:900;color:var(--pink)">¥{{o.totalAmount}}</div>
          </div>
        </div>
        <div class="empty" v-else>还没有订单，去逛逛吧～</div>
      </div>`,
    data() { return { list: [] }; },
    mounted() { API.myOrders().then(d => { this.list = Array.isArray(d) ? d : (d.records || []); }).catch(() => {}); },
    methods: {
      statusText(s) { return ({ 1: '待付款', 2: '已付款', 3: '已完成', 4: '已取消' })[s] || ('状态' + s); }
    }
  };


  // ============ 管理后台（仅管理员 role=3）============
  P.Admin = {
    template: `
      <div class="container page">
        <div class="page-head section-title">⚙️ 管理后台</div>
        <div class="admin-tabs">
          <button v-for="t in tabs" :key="t.key" :class="['tab',{on:tab===t.key}]" @click="switchTab(t.key)">{{t.label}}</button>
        </div>
        <div class="glass admin-panel">
          <!-- 用户管理 -->
          <div v-if="tab==='users'">
            <div class="panel-title">用户管理 <span class="muted">（封禁后该用户无法登录）</span></div>
            <div class="admin-list">
              <div v-for="u in users" :key="u.id" class="admin-row">
                <div class="row-main"><b>{{u.username}}</b> <span class="muted">ID {{u.id}} · {{roleText(u.role)}}</span></div>
                <div class="row-ops">
                  <span :class="['pill', u.status===1?'ok':'off']">{{u.status===1?'正常':'已封禁'}}</span>
                  <button class="btn sm" :class="u.status===1?'danger':'primary'" @click="ban(u)">{{u.status===1?'封禁':'解封'}}</button>
                </div>
              </div>
            </div>
          </div>
          <!-- 视频管理 -->
          <div v-if="tab==='videos'">
            <div class="panel-title">视频管理 <span class="muted">（下架后前台不再显示）</span></div>
            <div class="admin-list">
              <div v-for="v in videos" :key="v.video.id" class="admin-row">
                <div class="row-main"><b>{{v.video.title}}</b> <span class="muted">by {{v.username}}</span></div>
                <div class="row-ops">
                  <span :class="['pill', v.video.status===1?'ok':'off']">{{v.video.status===1?'上架中':'已下架'}}</span>
                  <button class="btn sm" @click="toggleVideo(v.video)">{{v.video.status===1?'下架':'上架'}}</button>
                </div>
              </div>
            </div>
          </div>
          <!-- 商品管理 -->
          <div v-if="tab==='goods'">
            <div class="panel-title">商品管理 <span class="muted">（下架衣服等商品）</span></div>
            <div class="admin-list">
              <div v-for="g in goods" :key="g.id" class="admin-row">
                <div class="row-main"><b>{{g.goodsName}}</b> <span class="muted">¥{{g.minPrice}}</span></div>
                <div class="row-ops">
                  <span :class="['pill', g.status===1?'ok':'off']">{{g.status===1?'上架中':'已下架'}}</span>
                  <button class="btn sm" @click="toggleGoods(g)">{{g.status===1?'下架':'上架'}}</button>
                </div>
              </div>
            </div>
          </div>
          <!-- 优惠券 -->
          <div v-if="tab==='coupons'">
            <div class="panel-title">发布优惠券</div>
            <div class="admin-form">
              <input v-model="coupon.couponName" placeholder="券名称，如 满100减20">
              <input v-model.number="coupon.discountValue" type="number" placeholder="优惠金额">
              <input v-model.number="coupon.thresholdAmount" type="number" placeholder="满多少元">
              <input v-model.number="coupon.totalCount" type="number" placeholder="发放数量">
              <button class="btn primary" @click="publishCoupon">发布</button>
            </div>
            <div class="admin-list">
              <div v-for="c in coupons" :key="c.id" class="admin-row">
                <div class="row-main"><b>{{c.couponName}}</b> <span class="muted">满{{c.thresholdAmount}}减{{c.discountValue}} · 已领{{c.claimedCount}}/{{c.totalCount}}</span></div>
              </div>
            </div>
          </div>
          <!-- 活动 -->
          <div v-if="tab==='activities'">
            <div class="panel-title">发布活动</div>
            <div class="admin-form">
              <input v-model="activity.title" placeholder="活动标题">
              <input v-model="activity.description" placeholder="活动简介">
              <input v-model.number="activity.discountValue" type="number" placeholder="优惠值（如 8 表示8折）">
              <input v-model.number="activity.durationDays" type="number" placeholder="持续天数">
              <button class="btn primary" @click="publishActivity">发布</button>
            </div>
            <div class="admin-list">
              <div v-for="a in activities" :key="a.id" class="admin-row">
                <div class="row-main"><b>{{a.title}}</b> <span class="muted">{{a.description}}</span></div>
                <div class="row-ops">
                  <span :class="['pill', a.status===1?'ok':'off']">{{a.status===1?'进行中':'已下架'}}</span>
                  <button class="btn sm" v-if="a.status===1" @click="offActivity(a)">下架</button>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>`,
    data() {
      return {
        tab: 'users',
        tabs: [
          { key: 'users', label: '用户管理' }, { key: 'videos', label: '视频管理' },
          { key: 'goods', label: '商品管理' }, { key: 'coupons', label: '优惠券' }, { key: 'activities', label: '活动管理' }
        ],
        users: [], videos: [], goods: [], coupons: [], activities: [],
        coupon: { couponName: '', discountValue: null, thresholdAmount: null, totalCount: 100 },
        activity: { title: '', description: '', discountValue: null, durationDays: 30 }
      };
    },
    mounted() { this.load(); },
    methods: {
      load() {
        API.adminUsers().then(d => this.users = d || []).catch(() => {});
        API.adminVideos().then(d => this.videos = d || []).catch(() => {});
        API.adminCoupons().then(d => this.coupons = d || []).catch(() => {});
        API.adminActivities().then(d => this.activities = d || []).catch(() => {});
        if (this.tab === 'goods') this.loadGoods();
      },
      loadGoods() { API.goodsList({ page: 1, size: 100 }).then(d => this.goods = d.records || []).catch(() => {}); },
      switchTab(t) { this.tab = t; if (t === 'goods') this.loadGoods(); },
      roleText(r) { return ({ 1: '买家', 2: '商家', 3: '管理员' })[r] || '用户'; },
      ban(u) {
        API.adminToggleBan(u.id, u.status === 1 ? 2 : 1).then(() => {
          this.$toast(u.status === 1 ? '已封禁 ' + u.username : '已解封', 'ok');
          u.status = u.status === 1 ? 2 : 1;
        }).catch(e => this.$toast(e.message, 'err'));
      },
      toggleVideo(v) {
        API.adminToggleVideo(v.id, v.status !== 1).then(() => { v.status = v.status === 1 ? 2 : 1; this.$toast('操作成功', 'ok'); }).catch(e => this.$toast(e.message, 'err'));
      },
      toggleGoods(g) {
        API.adminToggleGoods(g.id, g.status !== 1).then(() => { g.status = g.status === 1 ? 2 : 1; this.$toast('操作成功', 'ok'); }).catch(e => this.$toast(e.message, 'err'));
      },
      publishCoupon() {
        if (!this.coupon.couponName) return this.$toast('请填券名称', 'err');
        API.adminPublishCoupon({ ...this.coupon, couponType: 2, scopeType: 0, validDays: 7 }).then(() => {
          this.$toast('优惠券发布成功', 'ok'); this.coupon.couponName = ''; this.load();
        }).catch(e => this.$toast(e.message, 'err'));
      },
      publishActivity() {
        if (!this.activity.title) return this.$toast('请填活动标题', 'err');
        API.adminPublishActivity({ ...this.activity, discountType: 1 }).then(() => {
          this.$toast('活动发布成功', 'ok'); this.activity.title = ''; this.load();
        }).catch(e => this.$toast(e.message, 'err'));
      },
      offActivity(a) {
        API.adminToggleActivity(a.id).then(() => { a.status = 3; this.$toast('已下架', 'ok'); }).catch(e => this.$toast(e.message, 'err'));
      }
    }
  };

  // ============ 申请成为卖家（买家自助开通）============
  P.Apply = {
    template: `
      <div class="container page">
        <div class="page-head section-title">✨ 申请成为卖家</div>
        <div class="glass apply-card">
          <div class="apply-intro">
            <div class="apply-emoji">🏪</div>
            <h2>开一家属于你的谷子小店</h2>
            <p class="muted">开通后你可以上架商品、新增类目、和买家聊天，平台身份会从买家变成商家。</p>
          </div>
          <div class="admin-form vertical">
            <input v-model="shopName" placeholder="给你的店铺起个名字（留空则用「用户名的小店」）" maxlength="40">
            <button class="btn primary" @click="submit" :disabled="loading">{{loading?'开通中...':'立即开通卖家身份'}}</button>
          </div>
          <div class="apply-tips">
            <p>✓ 无需审核，提交后立即生效</p>
            <p>✓ 一个账号只能开通一家店铺</p>
            <p>✓ 开通后顶部会出现「我的店铺」入口</p>
          </div>
        </div>
      </div>`,
    data() { return { shopName: '', loading: false }; },
    methods: {
      async submit() {
        this.loading = true;
        try {
          await API.merchantApply(this.shopName.trim());
          localStorage.setItem('sg_role', '2');
          this.$toast('开通成功，欢迎成为卖家！', 'ok');
          this.$router.push('/shop');
        } catch (e) {
          this.$toast(e.message || '开通失败', 'err');
        } finally { this.loading = false; }
      }
    }
  };

  // ============ 商家店铺（仅商家 role=2）============
  P.Shop = {
    template: `
      <div class="container page">
        <div class="page-head section-title">🏪 我的店铺</div>
        <div class="glass shop-head">
          <div><h2>{{home.shop ? home.shop.shopName : '我的店铺'}}</h2>
          <div class="muted">在售商品 {{home.goodsCount || 0}} 件</div></div>
        </div>
        <div class="admin-tabs">
          <button :class="['tab',{on:tab==='goods'}]" @click="tab='goods'">我的商品</button>
          <button :class="['tab',{on:tab==='add'}]" @click="tab='add'">上架商品</button>
          <button :class="['tab',{on:tab==='cats'}]" @click="tab='cats'">新增类目</button>
        </div>
        <div class="glass admin-panel">
          <div v-if="tab==='goods'">
            <div class="admin-list">
              <div v-for="g in home.goods || []" :key="g.id" class="admin-row">
                <div class="row-main"><b>{{g.goodsName}}</b> <span class="muted">¥{{g.minPrice}}</span></div>
                <div class="row-ops"><span :class="['pill',g.status===1?'ok':'off']">{{g.status===1?'在售':'已下架'}}</span>
                <button class="btn sm" @click="toggle(g)">{{g.status===1?'下架':'上架'}}</button></div>
              </div>
            </div>
            <div class="empty" v-if="!(home.goods||[]).length">暂无商品，去上架一件吧</div>
          </div>
          <div v-if="tab==='add'" class="admin-form vertical">
            <input v-model="fg.goodsCode" placeholder="商品编码，如 MY-GOODS-001">
            <input v-model="fg.goodsName" placeholder="商品名称">
            <input v-model.number="fg.ipId" type="number" placeholder="IP ID（可在商品页查看现有商品IP）">
            <input v-model.number="fg.characterId" type="number" placeholder="角色 ID">
            <input v-model.number="fg.minPrice" type="number" placeholder="最低价">
            <input v-model="fg.images" placeholder="图片路径（可选）">
            <input v-model="fg.detail" placeholder="商品描述（可选）">
            <button class="btn primary" @click="addGoods">上架</button>
          </div>
          <div v-if="tab==='cats'">
            <div class="admin-form">
              <input v-model="fc.categoryName" placeholder="新类目名称">
              <input v-model.number="fc.parentId" type="number" placeholder="父类目ID（可选，填了就是二级）">
              <button class="btn primary" @click="addCategory">新增</button>
            </div>
            <div class="admin-list">
              <div v-for="c in categories" :key="c.id" class="admin-row">
                <div class="row-main">{{c.categoryName}} <span class="muted">ID {{c.id}} · {{c.level===1?'一级':'二级'}}</span></div>
              </div>
            </div>
          </div>
        </div>
      </div>`,
    data() { return { tab: 'goods', home: {}, categories: [], fg: {}, fc: {} }; },
    mounted() { this.load(); },
    methods: {
      load() {
        API.merchantHome().then(d => this.home = d || {}).catch(e => this.$toast(e.message, 'err'));
        API.merchantCategories().then(d => this.categories = d || []).catch(() => {});
      },
      toggle(g) { API.merchantToggleGoods(g.id, g.status === 1 ? 2 : 1).then(() => { g.status = g.status === 1 ? 2 : 1; this.$toast('操作成功', 'ok'); }).catch(e => this.$toast(e.message, 'err')); },
      addGoods() {
        if (!this.fg.goodsName || !this.fg.goodsCode) return this.$toast('请填编码和名称', 'err');
        API.merchantAddGoods(this.fg).then(() => { this.$toast('上架成功', 'ok'); this.fg = {}; this.tab = 'goods'; this.load(); }).catch(e => this.$toast(e.message, 'err'));
      },
      addCategory() {
        if (!this.fc.categoryName) return this.$toast('请填类目名称', 'err');
        API.merchantAddCategory(this.fc).then(() => { this.$toast('类目已新增', 'ok'); this.fc = {}; this.load(); }).catch(e => this.$toast(e.message, 'err'));
      }
    }
  };

  // ============ 聊天页（买家↔卖家）============
  P.Chat = {
    template: `
      <div class="container page">
        <div class="page-head section-title">💬 消息中心</div>
        <div class="chat-wrap glass">
          <div class="chat-side">
            <div class="chat-side-title">会话列表</div>
            <div v-for="s in sessions" :key="s.session.id" :class="['chat-item',{on:s.session.id===sid}]" @click="open(s.session.id)">
              <div class="ci-name">{{s.peerName}}</div>
              <div class="ci-last">{{s.session.lastMessage||'打个招呼吧～'}}</div>
              <div class="ci-goods" v-if="s.goodsName">关于：{{s.goodsName}}</div>
            </div>
            <div class="empty" v-if="!sessions.length">还没有会话，去商品详情页联系卖家吧</div>
          </div>
          <div class="chat-main">
            <template v-if="sid">
              <div class="chat-head">{{peerName}}</div>
              <div class="chat-body">
                <div v-for="m in messages" :key="m.id" :class="['bubble', m.senderId===myId?'mine':'theirs']">{{m.content}}</div>
                <div class="empty" v-if="!messages.length">说点什么吧～</div>
              </div>
              <div class="chat-input">
                <input v-model="draft" @keyup.enter="send" placeholder="输入消息，回车发送">
                <button class="btn primary" @click="send">发送</button>
              </div>
            </template>
            <div class="empty" v-else>选择左侧会话开始聊天</div>
          </div>
        </div>
      </div>`,
    data() { return { sessions: [], messages: [], sid: null, draft: '', peerName: '', myId: null }; },
    mounted() {
      this.myId = Number(localStorage.getItem('sg_uid') || 0);
      this.loadSessions();
      if (this.$route.params.sessionId) this.open(this.$route.params.sessionId);
      this.timer = setInterval(() => { if (this.sid) this.loadMessages(false); }, 3000);
    },
    beforeUnmount() { clearInterval(this.timer); },
    methods: {
      loadSessions() { API.chatSessions().then(d => this.sessions = d || []).catch(() => {}); },
      open(id) {
        this.sid = id;
        const s = this.sessions.find(x => x.session.id === id);
        this.peerName = s ? s.peerName : '聊天';
        this.loadMessages(true);
      },
      loadMessages(markRead) { API.chatMessages(this.sid).then(d => { this.messages = d || []; if (markRead) this.loadSessions(); }).catch(() => {}); },
      send() {
        const text = this.draft.trim(); if (!text || !this.sid) return;
        API.chatSend(this.sid, text).then(() => { this.draft = ''; this.loadMessages(false); this.loadSessions(); }).catch(e => this.$toast(e.message, 'err'));
      }
    }
  };

  global.Pages = P;
})(window);
