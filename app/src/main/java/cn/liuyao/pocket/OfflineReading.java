package cn.liuyao.pocket;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

final class OfflineReading {
    private static final String BASIC = "典籍/增删卜易/003_卷之一/";
    private static final String ADVANCED = "典籍/增删卜易/039_卷之二/";
    private static final String MATTERS = "典籍/增删卜易/048_卷之三/";
    private static final String TOPICS = "典籍/增删卜易/085_卷之四/";
    private static final String TOPIC_INDEX = "专题/占事分类/";
    static final String COINS = BASIC + "005_占卦法章.md";
    static final String PALACES = BASIC + "007_八宫章.md";
    static final String NAJIA = "典籍/卜筮正宗/005_启蒙节要/020_十五、纳甲装卦歌（从下装起）.md";
    static final String MULTIPLE = "典籍/卜筮正宗/132_十八问答附占验/149_第十七问 用神多现.md";
    static final String BRANCHES = BASIC + "009_浑天甲子章.md";
    static final String USE_GOD = BASIC + "013_用神章.md";
    static final String SUPPORT = BASIC + "014_用神、元神、忌神、仇神章.md";
    static final String MOTION = BASIC + "020_动变生克冲合章.md";
    static final String SHENG_WANG = BASIC + "021_四时旺相章.md";
    static final String MONTH = BASIC + "022_月将章.md";
    static final String DAY = BASIC + "023_日辰章.md";
    static final String SPIRITS = BASIC + "024_六神章.md";
    static final String VOID = BASIC + "034_旬空章.md";
    static final String BREAK = ADVANCED + "040_月破章.md";
    static final String HIDDEN = ADVANCED + "041_飞伏神章.md";
    static final String PROGRESS = ADVANCED + "042_进神退神章.md";
    static final String SEX_CHAPTER = TOPICS + "106_胎孕章.md";
    static final int SELF = 5;
    static final int OTHER_PERSON = 6;
    static final int AUTO = -1;
    static final String[] TARGETS = {"兄弟", "子孙", "妻财", "官鬼", "父母", "世爻", "应爻"};

    enum Group {
        MONEY("财务与交易"), WORK("工作与事业"), STUDY("学习与考试"), COUPLE("感情与婚姻"),
        FAMILY("家庭与子女"), HEALTH("健康与照护"), JOURNEY("出行与联络"),
        HOME("房屋与居住"), DISPUTE("纠纷与寻物"), DAILY("天时与日常"), OTHER("其他");

        final String label;
        Group(String label) { this.label = label; }
    }

    enum Topic {
        WEALTH("wealth", "求财", Group.MONEY, 2, MATTERS + "084_求财章.md", "收入 进账 报酬 提成"),
        RELATIONSHIP("relationship", "感情", Group.COUPLE, OTHER_PERSON, TOPICS + "100_婚姻章.md", "爱情 恋爱 暧昧 桃花 对象"),
        CAREER("career", "求职", Group.WORK, 3, MATTERS + "062_求名章.md", "应聘 面试 入职 跳槽 offer"),
        TRAVEL("travel", "出行", Group.JOURNEY, SELF, TOPICS + "110_出行章.md", "旅游 通勤 路程 行程 出门"),
        OTHER("other", "其他／自定用神", Group.OTHER, AUTO, USE_GOD, "自定义 其他 通用"),
        BIRTH_SEX("birth-sex", "占男女", Group.FAMILY, 1, SEX_CHAPTER, "胎儿 性别 生男 生女"),

        BUSINESS("business", "开店／经营", Group.MONEY, 2, TOPICS + "088_开行开店及各项铺面章.md", "创业 网店 客流 电商 营业"),
        SALE("sale", "销售／成交", Group.MONEY, 2, TOPICS + "091_卖货宜守宜动章.md", "订单 生意 交易 出售 卖出"),
        PURCHASE("purchase", "采购／购物", Group.MONEY, AUTO, TOPICS + "093_买何货为吉章.md", "购买 消费 买货 网购 选品"),
        DEBT("debt", "索债／回款", Group.MONEY, 2, TOPICS + "095_放债索债章.md", "欠款 尾款 结算 讨债 催收"),
        BORROW("borrow", "借贷／融资", Group.MONEY, 2, TOPICS + "094_借贷章.md", "贷款 借钱 授信 资金 批款"),
        INVESTMENT("investment", "投资／合作经营", Group.MONEY, 2, TOPICS + "089_投行损益章.md", "理财 入股 基金 股份 投资 股票"),
        REFUND("refund", "退款／赔偿款", Group.MONEY, 2, TOPIC_INDEX + "求财与交易.md", "退款 退货 理赔 补偿 赔付"),
        INCOME("income", "薪资／奖金", Group.MONEY, 2, MATTERS + "084_求财章.md", "工资 加薪 奖金 分红 绩效 报销"),
        CONTRACT("contract", "签约／协议／手续", Group.MONEY, 4, TOPIC_INDEX + "求财与交易.md", "合同 签约 交易手续 票据 付款凭证"),

        PROMOTION("promotion", "晋升／转正", Group.WORK, 3, MATTERS + "070_升选候补章.md", "升职 提拔 转正 定岗 职级 评职称"),
        TRANSFER("transfer", "岗位调动／异地任职", Group.WORK, 3, MATTERS + "071_升迁何方章.md", "调岗 调职 外派 调任 派驻"),
        ON_JOB("on-job", "在职发展／职场表现", Group.WORK, 3, MATTERS + "072_在任吉凶章.md", "项目 工作团队 绩效 工作前景"),
        RESIGN("resign", "离职／辞职／请假", Group.WORK, SELF, MATTERS + "079_养亲、告病、辞官章.md", "辞职 离职 停职 退职 请假"),
        LEADERSHIP("leadership", "竞聘／竞选／任命", Group.WORK, 3, MATTERS + "076_署印谋差章.md", "竞聘 选拔 任命 负责人 接任"),
        TEAM("team", "合作伙伴／团队配合", Group.WORK, OTHER_PERSON, TOPICS + "088_开行开店及各项铺面章.md", "合伙 同事 客户 合作 伙伴 供应商"),
        REVIEW("review", "审批／文书结果", Group.WORK, 4, "典籍/易林补遗/第021–040章/040_文书消息章第三十七.md", "申报 批复 证件 文件 执照 公文 材料"),

        STUDY("study", "学业／技能学习", Group.STUDY, AUTO, MATTERS + "059_学业章.md", "学习 课程 技能 学业 培训"),
        EXAM("exam", "考试／考证／成绩", Group.STUDY, 4, MATTERS + "063_童试章.md", "考试 成绩 笔试 驾考 考证 公考"),
        ADMISSION("admission", "升学／录取／选拔", Group.STUDY, 3, MATTERS + "067_发案挂榜章.md", "升学 录取 考研 中考 高考 放榜 保研"),
        TEACHER("teacher", "择校／求师", Group.STUDY, 4, MATTERS + "061_延师章.md", "择校 学校 导师 老师 升班 培训班"),
        RESEARCH("research", "论文／研究成果", Group.STUDY, 4, MATTERS + "060_治经章.md", "论文 投稿 答辩 毕业 学术 研究科研"),

        MARRIAGE("marriage", "婚姻／结婚", Group.COUPLE, OTHER_PERSON, TOPICS + "100_婚姻章.md", "婚姻 结婚 嫁娶 提亲 订婚 领证"),
        REUNION("reunion", "分手／复合", Group.COUPLE, OTHER_PERSON, TOPIC_INDEX + "婚姻与胎产.md", "旧爱 前任 复合 分手 重新联系"),
        SPOUSE("spouse", "伴侣关系／夫妻相处", Group.COUPLE, OTHER_PERSON, MATTERS + "057_夫妇章.md", "夫妻 伴侣 感情危机 离婚 同居"),
        MATCH("match", "相亲／追求对象", Group.COUPLE, OTHER_PERSON, TOPICS + "100_婚姻章.md", "相亲 脱单 追求 见面 缘分 桃花"),

        CHILDREN("children", "子女／亲子关系", Group.FAMILY, 1, MATTERS + "058_子嗣章.md", "子女 孩子 小孩 儿子 女儿 亲子"),
        PARENTS("parents", "父母／长辈", Group.FAMILY, 4, MATTERS + "055_父母寿元章.md", "长辈 父亲 母亲 老人 家长"),
        PEERS("peers", "兄弟姐妹／同辈亲友", Group.FAMILY, 0, MATTERS + "056_兄弟章.md", "兄弟 姐妹 同辈 亲戚"),
        PREGNANCY("pregnancy", "备孕／怀孕", Group.FAMILY, 1, SEX_CHAPTER, "怀孕 备孕 婚后生育 怀胎 胎孕"),
        BIRTH("birth", "生产／产期", Group.FAMILY, AUTO, TOPICS + "108_产期章.md", "分娩 待产 生产 生育 产期"),
        INFANT("infant", "婴幼儿情况", Group.FAMILY, 1, TOPICS + "109_婴儿否泰章.md", "新生儿 婴儿 宝宝 幼儿"),

        SELF_HEALTH("self-health", "本人健康／恢复", Group.HEALTH, SELF, TOPICS + "118_疾病章.md", "生病 康复 恢复 体检 身体 疾病"),
        FAMILY_HEALTH("family-health", "亲友健康／代问", Group.HEALTH, AUTO, TOPICS + "118_疾病章.md", "家人 病情 看病 亲友 健康 代占"),
        CARE("care", "就医安排／寻医", Group.HEALTH, AUTO, TOPICS + "122_延医章.md", "挂号 转院 医生 就医 择医 治疗"),
        PERSONAL("personal", "身心状态／个人整体", Group.HEALTH, SELF, MATTERS + "050_身命章.md", "状态 精力 压力 身命 身心 情绪"),

        JOURNEY_PLAN("journey-plan", "远行／出差／出国", Group.JOURNEY, SELF, TOPICS + "110_出行章.md", "出差 出国 旅行 签证 远行 行程"),
        VEHICLE("vehicle", "交通／车辆／船行", Group.JOURNEY, AUTO, TOPICS + "111_舟行章.md", "车辆 舟船 公交 车票 航班 过境"),
        RETURN("return", "行人归期／联系不上", Group.JOURNEY, AUTO, TOPICS + "113_行人章.md", "回家 归期 未归 找人 寻人 行人 在外 失联"),
        MESSAGE("message", "消息／回复／联络", Group.JOURNEY, 4, "典籍/易隐/306_行人占/313_六、音信.md", "音信 消息 联系 回音 通知 回复"),
        PARCEL("parcel", "快递／寄送／到货", Group.JOURNEY, AUTO, TOPIC_INDEX + "出行与行人.md", "快递 寄件 物流 包裹 到货 运输"),
        MEETING("meeting", "会面／约见／赴约", Group.JOURNEY, OTHER_PERSON, TOPICS + "112_同舟共行章.md", "会面 约见 见面 赴约 会客 访友"),

        BUY_HOUSE("buy-house", "买房／卖房／租房", Group.HOME, 4, TOPICS + "125_盖造、买宅、赁宅章.md", "置业 二手房 押金 租赁 房东 房产"),
        MOVING("moving", "搬家／迁居", Group.HOME, 4, TOPICS + "128_迁居过火章.md", "乔迁 搬家 新家 迁居 入住"),
        RENOVATION("renovation", "装修／修缮／动土", Group.HOME, 4, TOPICS + "127_修方动土章.md", "装修 翻新 修理 施工 工期 动工"),
        HOUSEHOLD("household", "家宅／居住环境", Group.HOME, 4, TOPICS + "124_家宅章.md", "家宅 风水 邻里 环境 居住 住宅 地理"),
        HOUSEMATES("housemates", "合租／共住／邻里", Group.HOME, OTHER_PERSON, TOPICS + "133_同居章.md", "合租 室友 同居 邻居 共住"),
        LAND("land", "地块／选址", Group.HOME, AUTO, TOPICS + "138_寻地章.md", "土地 选址 寻地 地址 铺面 栖址"),

        DISPUTE("dispute", "纠纷／调解", Group.DISPUTE, OTHER_PERSON, TOPICS + "115_斗殴争竞章.md", "纠纷 调解 冲突 争议 维权"),
        LAWSUIT("lawsuit", "诉讼／仲裁", Group.DISPUTE, SELF, TOPICS + "116_兴词举讼章.md", "官司 法院 案件 仲裁 审判 上诉"),
        AVOID("avoid", "防风险／投诉处理", Group.DISPUTE, SELF, TOPICS + "114_防非避讼章.md", "防范 投诉 纠纷 风险 检举"),
        LOST_ITEM("lost-item", "遗失物品", Group.DISPUTE, AUTO, "典籍/易林补遗/第121–140章/143_遗迷失物章第一百三十五.md", "失物 丢失 找手机 钥匙 证件 寻物"),
        LOST_PET("lost-pet", "宠物走失／寻找", Group.DISPUTE, 1, TOPIC_INDEX + "诉讼与失物.md", "宠物 走失 猫 狗 寻回 找猫"),

        WEATHER("weather", "天气／晴雨", Group.DAILY, AUTO, MATTERS + "049_天时章.md", "天气 降雨 气象 晴雨 下雨"),
        PET("pet", "宠物／动物情况", Group.DAILY, 1, "典籍/卜筮正宗/094_黄金策/114_二十、六畜.md", "宠物 猫狗 喂养 养殖 动物"),
        CONTEST("contest", "比赛／竞技", Group.DAILY, SELF, MATTERS + "074_武试章（亦可与文试参看）.md", "比赛 竞争 体育 赛事 竞技"),
        SCHEDULE("schedule", "时间／何时落实", Group.DAILY, AUTO, TOPIC_INDEX + "出行与行人.md", "时间 应期 日期 何时 什么时候 延迟");

        final String key;
        final String label;
        final Group group;
        final int defaultTarget;
        final String source;
        final String keywords;

        Topic(String key, String label, Group group, int defaultTarget, String source, String keywords) {
            this.key = key;
            this.label = label;
            this.group = group;
            this.defaultTarget = defaultTarget;
            this.source = source;
            this.keywords = keywords;
        }

        boolean matches(String query) {
            String available = (label + " " + group.label + " " + keywords).toLowerCase(java.util.Locale.ROOT);
            for (String term : query.trim().toLowerCase(java.util.Locale.ROOT).split("\\s+")) {
                if (!available.contains(term)) return false;
            }
            return true;
        }

        boolean genderedRelationship() {
            return this == RELATIONSHIP || this == MARRIAGE || this == MATCH || this == SPOUSE;
        }
    }

    enum Gender {
        UNSPECIFIED("不指定"), MALE("男"), FEMALE("女");
        final String label;
        Gender(String label) { this.label = label; }
    }

    record Evidence(String noteId, String quote) {
        int line(Knowledge.Note note) {
            int offset = note.body().indexOf(quote);
            if (offset < 0) return -1;
            int line = 0;
            for (int i = 0; i < offset; i++) if (note.body().charAt(i) == '\n') line++;
            return line;
        }
    }

    record Finding(String label, String text, List<String> sources, List<Evidence> evidence) {
        Finding(String label, String text, List<String> sources) { this(label, text, sources, List.of()); }
    }
    record Report(String summary, List<Finding> findings) {}

    static int target(String name) {
        for (int i = 0; i < TARGETS.length; i++) if (TARGETS[i].equals(name)) return i;
        return AUTO;
    }

    static Report read(Liuyao.Chart chart, Topic topic, String question, int manual, Gender gender, Knowledge knowledge) {
        List<Finding> result = new ArrayList<>();
        List<Knowledge.Note> rules = knowledge.useGodRules(topic.key, question);
        int selectedTarget = manual >= 0 ? manual : topic.defaultTarget;
        String[] basis = {topic.source, USE_GOD};
        String choice = manual >= 0 ? "手动选定" : "按「" + topic.label + "」取用";
        if (topic == Topic.BIRTH_SEX) {
            selectedTarget = topic.defaultTarget;
            choice = "按《胎孕章》取胎儿用神";
        } else if (manual < 0 && topic.genderedRelationship() && gender != Gender.UNSPECIFIED) {
            selectedTarget = gender == Gender.MALE ? 2 : 3;
            choice = gender == Gender.MALE ? "按《婚姻章》的男占传统取法" : "按《婚姻章》的女占传统取法";
        }
        if (topic != Topic.BIRTH_SEX && manual < 0 && !rules.isEmpty()) {
            int importedTarget = target(rules.get(0).metadata().get("use-god"));
            boolean consistent = true;
            for (Knowledge.Note note : rules) {
                if (target(note.metadata().get("use-god")) != importedTarget) consistent = false;
            }
            if (consistent) {
                selectedTarget = importedTarget;
                basis = noteIds(rules);
                choice = "按命中的导入取用规则";
            } else {
                add(result, "取用规则分歧", "多篇导入笔记给出不同用神，当前沿用默认取法。可手动选定用神。", noteIds(rules));
            }
        }
        if (selectedTarget < 0) {
            add(result, "用神待定", "请按所问的人或事选择六亲，或指定世爻、应爻，再查看针对性的解读。", basis);
            OfflineEvidence.describe(chart, result, knowledge);
            appendImported(result, knowledge, topic, question, "", chart);
            return new Report("排盘已完成，请先明确所问对象。", result);
        }
        add(result, "取用神", choice + "，本次以「" + TARGETS[selectedTarget] + "」为用。"
                + (topic == Topic.RELATIONSHIP && manual < 0 && selectedTarget == OTHER_PERSON
                    ? "感情占先看世应，以应爻指代对方。也可指定妻财或官鬼，按你要问的对象取用。" : ""), basis);

        List<Integer> candidates;
        boolean concealed = false;
        if (selectedTarget == SELF || selectedTarget == OTHER_PERSON) {
            candidates = Collections.singletonList(selectedTarget == SELF ? chart.placement.host() : chart.placement.guest());
        } else {
            candidates = chart.candidates(selectedTarget, false);
            if (candidates.isEmpty()) { concealed = true; candidates = chart.candidates(selectedTarget, true); }
        }
        if (candidates.isEmpty()) {
            add(result, "用神未见", "本卦与本宫伏神中都未找到所选用神。", HIDDEN);
            OfflineEvidence.describe(chart, result, knowledge);
            return new Report("当前盘面找不到所选用神，适合复核取用。", result);
        }
        OfflineEvidence.Selection chosen = OfflineEvidence.select(chart, candidates, concealed, result, knowledge);
        OfflineEvidence.describe(chart, result, knowledge);
        if (topic == Topic.BIRTH_SEX) {
            String summary = birthReading(chart, result, chosen.position(), concealed, chosen.tied());
            appendImported(result, knowledge, topic, question, TARGETS[selectedTarget], chart);
            return new Report(summary, result);
        }
        String summary = OfflineEvidence.explain(chart, topic, question, gender, selectedTarget, chosen, result, knowledge);
        appendImported(result, knowledge, topic, question, TARGETS[selectedTarget], chart);
        return new Report(summary, result);
    }

    private static String birthReading(Liuyao.Chart chart, List<Finding> findings, int position,
                                       boolean concealed, boolean tied) {
        List<Integer> moving = new ArrayList<>();
        for (int i = 0; i < chart.values.length; i++) if (Liuyao.moving(chart.values[i])) moving.add(i);
        String name = Liuyao.name(chart.original);
        Boolean enclosure = switch (name) {
            case "离为火", "风泽中孚", "山雷颐", "山泽损" -> true;
            case "坎为水", "泽风大过", "雷山小过", "泽山咸", "雷风恒" -> false;
            default -> null;
        };
        Boolean male = null;
        String reason;
        if (moving.size() > 3) {
            reason = "本卦有" + moving.size() + "爻发动，《胎孕章》对此情形不定男女象。";
        } else if (!moving.isEmpty()) {
            int line = moving.get(moving.size() == 1 ? 0 : 1);
            male = !Liuyao.yang(chart.values[line]);
            String rule = switch (moving.size()) {
                case 1 -> "一爻发动，取该爻";
                case 2 -> "二爻发动，取较高的动爻";
                default -> "三爻发动，取居中的动爻";
            };
            reason = rule + "。" + Liuyao.POSITIONS[line] + (male ? "为阴动变阳。" : "为阳动变阴。");
        } else if (enclosure != null) {
            male = enclosure;
            reason = "六爻皆静，本卦" + name + "，按《胎孕章》取" + (male ? "阳包阴。" : "阴包阳。");
        } else if (concealed || tied) {
            reason = "六爻皆静且无卦包，需看子孙爻。" + (concealed ? "本卦子孙伏藏。" : "子孙多现，取用条件相同。");
        } else {
            male = Liuyao.yang(chart.values[position]);
            reason = "六爻皆静且无卦包，取" + Liuyao.POSITIONS[position] + (male ? "子孙为阳。" : "子孙为阴。");
        }
        add(findings, "《胎孕章》取象", reason, SEX_CHAPTER);
        String result = male == null ? "按《胎孕章》，盘面象意未定。" : "按《胎孕章》，盘面偏" + (male ? "男象。" : "女象。");
        return result + reason + "此为古籍象意，无法据此确定实际胎儿性别。";
    }

    private static void appendImported(List<Finding> findings, Knowledge knowledge, Topic topic, String question,
                                       String target, Liuyao.Chart chart) {
        String query = question + " " + (topic == Topic.OTHER ? "" : topic.label) + " " + target + " " + Liuyao.name(chart.original);
        List<Knowledge.Note> notes = knowledge.search(query, note -> note.imported()
                && !note.metadata().containsKey("liuyao-mode"), 3);
        if (!notes.isEmpty()) add(findings, "相关笔记", "", noteIds(notes));
    }

    private static String[] noteIds(List<Knowledge.Note> notes) {
        String[] ids = new String[notes.size()];
        for (int i = 0; i < ids.length; i++) ids[i] = notes.get(i).id();
        return ids;
    }

    private static void add(List<Finding> target, String label, String text, String... sources) {
        target.add(new Finding(label, text, Arrays.asList(sources)));
    }
}
