[中文](README.md) · [English](README.en.md)

# HotelDesk · 知华酒店客房预订系统

[知华科技（上海如静知华信息科技有限公司）](https://www.zhuatech.cn/) · v1.0.0 · Vue 3 · Spring Boot · MySQL 8.4

顾客自助订房和前台电话代订共用单店房态。按入住到离店之间的每一晚核价、查库存，收定金后审核，到店登记房号，离店结清尾款。

**商业授权与定制开发**　微信 zhuatech / zhuatech2 · [han@zhuatech.cn](mailto:han@zhuatech.cn) · [操作手册](docs/operations.md) · [非商业许可](LICENSE)

![客房预订](docs/images/orders-1440.png)

## 住客自助

选入住、离店日期和早餐方案，再看房型、须知、逐晚价格和定金。登录后提交，可在我的预订查单或取消。下列画面来自独立测试环境，房型插图为示意。

<img src="docs/images/guest-390.png" width="238" alt="查房"> <img src="docs/images/room.png" width="238" alt="房型详情"> <img src="docs/images/booking.png" width="238" alt="逐晚核价">

<img src="docs/images/receipt.png" width="238" alt="待付定金"> <img src="docs/images/mine.png" width="238" alt="我的预订"> <img src="docs/images/desk-book.png" width="238" alt="前台录入">

[桌面订房](docs/images/guest-1440.png) · [小屏订房](docs/images/guest-320.png)

## 前台房态与交接

周末按周六、周日计。指定日价格优先，可为单日单独设置房量。离店日不占房，某晚不足则整单拒绝。下单后暂留，超时、拒绝或取消自动释放。

![七日房态](docs/images/calendar.png)

![预订办理](docs/images/detail-1440.png)

<img src="docs/images/orders-390.png" width="238" alt="移动列表"> <img src="docs/images/edit-390.png" width="238" alt="修改资料"> <img src="docs/images/checkin.png" width="238" alt="入住办理">

[房价维护](docs/images/rooms.png) · [指定日调整](docs/images/special.png) · [预订设置](docs/images/policy.png) · [会员](docs/images/members.png) · [审计](docs/images/audit.png) · [失败重试](docs/images/retry.png)

![经营台账](docs/images/ledger.png)

定金可固定、全额或免收。支持本店储值与积分，线下收退款由员工核实后记账。未接微信、短信、银行、门锁或第三方支付。手机号为本地账号，未验号。公开营业前须补充身份核验及 HTTPS。仅整晚按房型计量，房号作登记。

## 安装启动

需 Node.js 24.19+ 与 Docker Compose v2。首次运行使用独立项目名和空库。

```sh
npm ci --ignore-scripts
npm run verify
node scripts/init-env.js
docker compose -p hotel up -d --build --wait --wait-timeout 180
```

[顾客端](http://127.0.0.1:4359/) · [员工端](http://127.0.0.1:4359/admin.html)。初始管理员 admin，随机密码见本机 .env 中的 ADMIN_PASSWORD。先改密、核对示例房型和价格。权限、备份恢复、限流和测试步骤见[部署与操作手册](docs/operations.md)。

## 授权与联系

仅供个人学习、技术研究与非商业交流。商业交付、企业私有部署及二次开发须事先取得书面授权。请保留[许可](LICENSE)、[第三方声明](vendor/README.md)与署名。设计流程参考 [unslop](https://github.com/heydamir/unslop)，Damir Sokolovsky (@heydamir)，[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)。

[han@zhuatech.cn](mailto:han@zhuatech.cn) · [jack@zhuatech.cn](mailto:jack@zhuatech.cn) · [WhatsApp +86 17521234993](https://wa.me/8617521234993)

| 微信 zhuatech | 微信 zhuatech2 |
|---|---|
| <img src="public/brand/wechat-zhuatech.png" width="180" alt="微信 zhuatech"> | <img src="public/brand/wechat-zhuatech2.png" width="180" alt="微信 zhuatech2"> |
