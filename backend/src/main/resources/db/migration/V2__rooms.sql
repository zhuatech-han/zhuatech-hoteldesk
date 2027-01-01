-- 知华科技 HotelDesk · https://www.zhuatech.cn/ · 商业授权微信 zhuatech / zhuatech2
create table policy(
 id int primary key, rev int default 0, hotel varchar(48), notice varchar(300), online int,
 opening varchar(5), closing varchar(5), closed varchar(7), extra varchar(24),
 mode_name varchar(10), fixed_fee int, ttl int, refund_minutes int, day_max int, week_max int
);
insert into policy values(1,0,'知华客栈','14:00 后入住，次日 12:00 前退房。请携带有效证件。',1,'00:00','23:59','','到店需求','固定',10000,15,1440,3,8);
create table room(
 id int auto_increment primary key, rev int default 0, title varchar(40) unique, intro varchar(200),
 beds int, capacity int, weekday_fee int, weekend_fee int, breakfast int, art int, active int
);
insert into room(title,intro,beds,capacity,weekday_fee,weekend_fee,breakfast,art,active) values
('庭院大床房','28 m² · 1.8 米大床 · 临内庭，带独立书桌',2,6,32800,39800,4800,1,1),
('江景双床房','32 m² · 两张 1.2 米单床 · 临江落地窗',2,4,38800,46800,5600,2,1),
('露台家庭套房','56 m² · 一大一小两张床 · 独立会客区',3,2,62800,76800,6800,3,1);
create table special(room_id int, stay date, rev int default 1, capacity int, fee int, primary key(room_id,stay), foreign key(room_id) references room(id));
create table member(
 id int auto_increment primary key, phone varchar(11) unique, title varchar(32), pwd varchar(80) not null,
 state varchar(10) default '正常', discount int default 100, balance bigint default 0, points bigint default 0, rev int default 0, generation int default 0,
 check(balance>=0 and points>=0)
);
create table booking(
 id bigint auto_increment primary key, code varchar(32) unique not null, request_id varchar(40) unique, fingerprint varchar(64),
 channel varchar(8), creator varchar(50), member_id int, phone varchar(11), title varchar(32), memo varchar(200), extra varchar(110), arrival varchar(5),
 created bigint, placed date, arrive date, depart date, room_id int, room_name varchar(40), service varchar(12),
 qty int, persons int, discount int, total bigint, deposit bigint, expires bigint, window_mins int,
 state varchar(16), paid bigint default 0, tender varchar(10) default '', credits int default 0, rev int default 0, comment_text varchar(300) default '', liked int default 0,
 index(placed,phone),index(state,expires),index(member_id),index(arrive),foreign key(room_id) references room(id),foreign key(member_id) references member(id)
);
create table night(
 code varchar(32), stay date, room_id int, qty int, fee int, tier varchar(10),
 primary key(code,stay),index(room_id,stay),foreign key(code) references booking(code)
);
create table history(
 id bigint auto_increment primary key, code varchar(32), at_ms bigint, actor varchar(50), operation varchar(32), state varchar(16), note varchar(250), index(code)
);
create table ledger(
 id bigint auto_increment primary key, code varchar(32), biz_day date, at_ms bigint, actor varchar(50), operation varchar(32),
 tender varchar(12), amount bigint, credits int, index(biz_day)
);
