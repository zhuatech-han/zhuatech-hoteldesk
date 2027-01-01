[中文](README.md) · [English](README.en.md)

# HotelDesk · Hotel reservations

[ZhuaTech · 上海如静知华信息科技有限公司](https://www.zhuatech.cn/) · v1.0.0 · Vue 3 · Spring Boot · MySQL 8.4

Guests and receptionists book against the same nightly inventory at one property. The server checks every night before accepting a stay, records deposits and refunds, and tracks approval, arrival and departure.

**Licensing and customization** · WeChat zhuatech / zhuatech2 · [han@zhuatech.cn](mailto:han@zhuatech.cn) · [Operator guide in Chinese](docs/operations.md) · [Non-commercial license](LICENSE)

![Reservation desk](docs/images/orders-1440.png)

## Booking a room

Choose dates and breakfast service. Review the room, property rules, nightly prices and deposit. Sign in to book, view the receipt or cancel. The screenshots show test data and original room illustrations. The application interface is in Chinese.

<img src="docs/images/guest-390.png" width="238" alt="Availability"> <img src="docs/images/room.png" width="238" alt="Room"> <img src="docs/images/booking.png" width="238" alt="Price by night">

<img src="docs/images/receipt.png" width="238" alt="Deposit due"> <img src="docs/images/mine.png" width="238" alt="My bookings"> <img src="docs/images/desk-book.png" width="238" alt="Reception">

[Desktop](docs/images/guest-1440.png) · [Small screen](docs/images/guest-320.png)

## Reception

Saturday and Sunday use weekend rates. A date override takes precedence. Check-out day is excluded. If one night sells out, the entire request fails. Unpaid holds expire. Cancellation and rejection release capacity.

![Seven-day inventory](docs/images/calendar.png)

![Booking details](docs/images/detail-1440.png)

<img src="docs/images/orders-390.png" width="238" alt="Mobile desk"> <img src="docs/images/edit-390.png" width="238" alt="Edit details"> <img src="docs/images/checkin.png" width="238" alt="Check-in">

[Rates](docs/images/rooms.png) · [Override](docs/images/special.png) · [Rules](docs/images/policy.png) · [Membership](docs/images/members.png) · [Audit](docs/images/audit.png) · [Retry](docs/images/retry.png)

![Daily ledger](docs/images/ledger.png)

Deposits can be fixed, waived or set to the full price. Guests can use local stored value and points. Reception records offline payments and refunds after verifying them. No external payment, WeChat, SMS or lock integration is included. Phone numbers are unverified account names. Verify ownership before linking a booking to an account. Add trusted identity verification and HTTPS before public use. Rooms are counted by type and night. Room numbers are recorded at arrival.

## Installation

Install Node.js 24.19+ and Docker Compose v2. Start with an empty database and a dedicated Compose project.

```sh
npm ci --ignore-scripts
npm run verify
node scripts/init-env.js
docker compose -p hotel up -d --build --wait --wait-timeout 180
```

[Guests](http://127.0.0.1:4359/) · [Staff](http://127.0.0.1:4359/admin.html). Sign in as admin with ADMIN_PASSWORD from the local .env file. Change the password and replace sample rates. Keep secrets and backups private. See the [operator guide](docs/operations.md) for access control, backup, restoration and isolated tests.

## License and contact

Personal study, technical research and non-commercial exchange only. Commercial delivery, enterprise deployment and customization require prior written authorization. Keep the [license](LICENSE), [third-party notices](vendor/README.md) and attribution. Design process based on [unslop](https://github.com/heydamir/unslop) by Damir Sokolovsky (@heydamir), [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).

[han@zhuatech.cn](mailto:han@zhuatech.cn) · [jack@zhuatech.cn](mailto:jack@zhuatech.cn) · [WhatsApp +86 17521234993](https://wa.me/8617521234993)

| WeChat zhuatech | WeChat zhuatech2 |
|---|---|
| <img src="public/brand/wechat-zhuatech.png" width="180" alt="WeChat zhuatech"> | <img src="public/brand/wechat-zhuatech2.png" width="180" alt="WeChat zhuatech2"> |
