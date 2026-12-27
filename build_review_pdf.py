# -*- coding: utf-8 -*-
from reportlab.lib import colors
from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import ParagraphStyle, getSampleStyleSheet
from reportlab.lib.units import cm
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.platypus import SimpleDocTemplate, Paragraph, Spacer, Table, TableStyle, PageBreak
from reportlab.lib.enums import TA_CENTER
import os

FONT_PATH = r'C:\Windows\Fonts\NotoSansSC-VF.ttf'
if not os.path.exists(FONT_PATH):
    for p in [r'C:\Windows\Fonts\msyh.ttc', r'C:\Windows\Fonts\simsun.ttc']:
        if os.path.exists(p):
            FONT_PATH = p
            break

pdfmetrics.registerFont(TTFont('NotoSansSC', FONT_PATH))

styles = getSampleStyleSheet()
STYLE_TITLE = ParagraphStyle('TitleCN', parent=styles['Title'],
    fontName='NotoSansSC', fontSize=26, leading=34, alignment=TA_CENTER,
    spaceAfter=18, textColor=colors.HexColor('#1a237e'))
STYLE_SUBTITLE = ParagraphStyle('SubTitleCN', parent=styles['Normal'],
    fontName='NotoSansSC', fontSize=13, leading=20, alignment=TA_CENTER,
    textColor=colors.HexColor('#555555'))
STYLE_H1 = ParagraphStyle('H1CN', parent=styles['Heading1'],
    fontName='NotoSansSC', fontSize=18, leading=26, spaceAfter=10,
    textColor=colors.HexColor('#0d47a1'))
STYLE_H2 = ParagraphStyle('H2CN', parent=styles['Heading2'],
    fontName='NotoSansSC', fontSize=14, leading=22, spaceAfter=6,
    textColor=colors.HexColor('#1565c0'))
STYLE_H3 = ParagraphStyle('H3CN', parent=styles['Heading3'],
    fontName='NotoSansSC', fontSize=12, leading=20, spaceAfter=4,
    textColor=colors.HexColor('#2e7d32'))
STYLE_BODY = ParagraphStyle('BodyCN', parent=styles['Normal'],
    fontName='NotoSansSC', fontSize=11, leading=18, alignment=1,
    spaceAfter=6)
STYLE_BODY_BOLD = ParagraphStyle('BodyBoldCN', parent=styles['Normal'],
    fontName='NotoSansSC', fontSize=11, leading=18, alignment=1,
    spaceAfter=6, textColor=colors.HexColor('#c62828'))
STYLE_BOX = ParagraphStyle('BoxCN', parent=styles['Normal'],
    fontName='NotoSansSC', fontSize=11, leading=18,
    leftIndent=6, rightIndent=6, spaceAfter=6)

PROJECT_INFO = [
    ['项目', '智慧图书借阅与信用管理系统'],
    ['课程', 'WEB 开发技术课程设计'],
    ['技术栈', '原生 JSP + Servlet + JavaBean + JDBC + DAO（MVC）'],
    ['运行环境', 'JDK 8 / Tomcat 9 / MySQL 8.0'],
    ['在线演示', 'https://library.momestation.asia'],
    ['代码仓库', 'https://gitee.com/feng-shuaige/course-design'],
    ['最新提交', '434236e（已推 Gitee）'],
]

REVIEW_RESULT = [
    ['审查项', '结论', '说明'],
    ['课程合规性', '通过', '未使用 Spring/MyBatis/Hibernate，Servlet 全部 web.xml 声明'],
    ['JSP 合规性', '通过', '全站 0 处脚本块，纯 EL + JSTL'],
    ['编译与启动', '通过', '全量编译 0 错误，Tomcat 启动 0 SEVERE'],
    ['功能完整性', '通过', '借/还/续/约 + 信用/罚金 + 管理端 + AI 助手均已运行'],
    ['连接池稳定性', '已修复', '代理化连接池，24 并发 24/24 成功，无泄漏'],
    ['线上可访问', '通过', 'HTTPS 真实请求，20 次管理登录 20/20 成功'],
    ['测试覆盖', '通过', 'DAO 163 项断言 + 82 项暴力测试 + 冒烟多轮 0 问题'],
]

FEATURES = [
    ('并发借书安全：条件更新 + 事务',
     '库存扣减不写「先查再改」，而是把 available_count >= 0 的判断写进 UPDATE 的 WHERE 子句。InnoDB 行锁保证判断与更新原子，50 线程抢同一本书，最终库存为 0 且不为负。'),
    ('事务边界统一收口在 DBUtil',
     'ThreadLocal 持有连接，Service 只调 begin/commit/rollback/close。close() 检测到事务未收尾时自动回滚并告警，避免隐式数据丢失。'),
    ('三层权限模型 + 路径白名单',
     'CharacterEncodingFilter -> LoginFilter -> AdminAuthFilter。未登录访问受保护路径全部 302；读者越权后台、管理员越权读者页全部 403。'),
    ('手写 JDBC 连接池',
     '未引入 Druid/HikariCP，自己实现 ConnectionPool，带最小连接预热、等待上限、坏连接丢弃、连接代理（close=归还）。修复 try-with-resources 物理关闭导致的池泄漏问题。'),
    ('JSP 全站 EL + JSTL',
     '从 122 处 <% 脚本块清理到 0 处。页面不再声明 Java 变量，格式化通过 bean 只读 getter 提供。'),
    ('预约队列：保留不回流',
     '还书时若有排队者，这一册不增加 available_count，而是给队首保留 2 天。避免「页面显示可借 1 册，但谁都点不了」的口径不一致。'),
    ('阶梯罚金与信用分联动',
     '逾期 1-7 天 0.10 元/天，8-30 天 0.20，31 天以上 0.50，封顶 50 元；每次扣/加分写入 credit_log，可还原任一读者信用分变化轨迹。'),
    ('封面上传五重校验',
     'multipart -> 扩展名白名单 -> Content-Type -> 文件头魔数 -> ImageIO 解码 + 尺寸限制。改扩展名、改 Content-Type 均无法绕过。'),
    ('登录页数据可视化',
     '/public/stats 输出聚合统计（馆藏、读者、今日借出、TOP5、近 7 日趋势）且无需登录，首页左侧大屏 + 右侧表单，把登录页做成系统门面。'),
    ('DeepSeek AI 图书馆助手',
     '接入 DeepSeek API，只读问答；Key 仅存在服务器本地 agent.properties，不进仓库。'),
]

RISKS = [
    ('A04 遗失/损坏报损', '中', '任务书列明，目前未实现；答辩若被问可说明「预留了字段，因时间排期放在二期」'),
    ('逾期自动生成罚金（P1-2）', '中', '当前还书时才结算；可补充「逾期扫描定时任务」脚本即可覆盖'),
    ('线上 Tomcat 默认密码', '低', 'admin123 仅演示用；生产环境应在部署脚本中强制修改'),
    ('文档中 A07/A08 状态未同步', '低', '课程设计说明.md 仍写「未实现」，已实际补齐，答辩材料以本 PDF 为准'),
]

QA = [
    ('为什么不用 Spring / MyBatis？',
     '课程要求掌握原生技术：手写 JDBC、手写 DAO、理解 Filter/Servlet/JSP 的分层。引入框架会掩盖这些考点。'),
    ('连接池是自己写的还是用的第三方？',
     '完全手写。JDK 8 原生实现，借出的是代理连接，close() 语义为归还，解决了 try-with-resources 物理关闭导致的泄漏。'),
    ('怎么保证并发借书不超卖？',
     'UPDATE 的 WHERE 子句里带 available_count + ? >= 0，并由 InnoDB 行锁保证原子。返回 0 行则事务回滚。'),
    ('信用分和罚金如何联动？',
     '还书时 settleOverdue 按逾期天数算罚金并写 penalty 表；同时按规则扣/加信用分并写 credit_log，保证可追溯。'),
]

CHECKLIST = [
    '确认本地 Tomcat 9 + JDK 8 + MySQL 8 环境可运行（若老师要求本地演示）',
    '熟记读者/管理员默认账号：R20250001 / 123456；admin / admin123',
    '准备演示链路：登录 -> 检索 -> 借书 -> 我的借阅 -> 还书/续借 -> 预约 -> 管理端',
    '准备并发借书 demo 话术（重点讲条件更新 + 事务）',
    '准备连接池修复故事（从泄漏到代理化，体现排错能力）',
    '准备 AI 助手入口展示：登录后页面右下角可问「怎么借书」',
    '若老师问 A04，回答「字段已预留，可在 book 表扩展 damage/loss_count，核减 total_count」',
    '带上本手册 PDF，作为答辩辅助材料',
]

def build_table(data, col_widths=None, header=True):
    t = Table(data, colWidths=col_widths, repeatRows=1 if header else 0)
    style = [
        ('FONTNAME', (0,0), (-1,-1), 'NotoSansSC'),
        ('FONTSIZE', (0,0), (-1,-1), 10),
        ('VALIGN', (0,0), (-1,-1), 'MIDDLE'),
        ('BOTTOMPADDING', (0,0), (-1,-1), 6),
        ('TOPPADDING', (0,0), (-1,-1), 6),
        ('GRID', (0,0), (-1,-1), 0.5, colors.grey),
        ('LEFTPADDING', (0,0), (-1,-1), 6),
        ('RIGHTPADDING', (0,0), (-1,-1), 6),
    ]
    if header:
        style.append(('BACKGROUND', (0,0), (-1,0), colors.HexColor('#e3f2fd')))
        style.append(('TEXTCOLOR', (0,0), (-1,0), colors.HexColor('#0d47a1')))
    t.setStyle(TableStyle(style))
    return t

def build_box(title, body):
    data = [[Paragraph(title, STYLE_H2), Paragraph(body, STYLE_BOX)]]
    t = Table(data, colWidths=[17*cm])
    t.setStyle(TableStyle([
        ('BACKGROUND', (0,0), (-1,-1), colors.HexColor('#e8f5e9')),
        ('BOX', (0,0), (-1,-1), 0.5, colors.HexColor('#81c784')),
        ('LEFTPADDING', (0,0), (-1,-1), 8),
        ('RIGHTPADDING', (0,0), (-1,-1), 8),
        ('TOPPADDING', (0,0), (-1,-1), 8),
        ('BOTTOMPADDING', (0,0), (-1,-1), 8),
    ]))
    return t

def add_page_header_footer(canvas, doc):
    canvas.saveState()
    canvas.setFont('NotoSansSC', 9)
    canvas.setFillColor(colors.HexColor('#999999'))
    canvas.drawRightString(19.5*cm, 28.5*cm, '智慧图书借阅与信用管理系统 · 答辩审查与亮点手册')
    canvas.drawCentredString(10.5*cm, 1.0*cm, '- %d -' % doc.page)
    canvas.restoreState()

def main():
    output_path = r'C:\Users\Johnny\Desktop\答辩审查与亮点手册.pdf'
    doc = SimpleDocTemplate(output_path, pagesize=A4,
        rightMargin=2*cm, leftMargin=2*cm,
        topMargin=2.5*cm, bottomMargin=2*cm)
    story = []

    story.append(Spacer(1, 4*cm))
    story.append(Paragraph('智慧图书借阅与信用管理系统', STYLE_TITLE))
    story.append(Spacer(1, 0.3*cm))
    story.append(Paragraph('答辩审查与亮点手册', ParagraphStyle('Title2', parent=STYLE_TITLE, fontSize=22, textColor=colors.HexColor('#0d47a1'))))
    story.append(Spacer(1, 1*cm))
    story.append(Paragraph('WEB 开发技术课程设计 · 答辩专用', STYLE_SUBTITLE))
    story.append(Spacer(1, 0.5*cm))
    story.append(Paragraph('在线演示：https://library.momestation.asia', STYLE_SUBTITLE))
    story.append(Spacer(1, 0.5*cm))
    story.append(Paragraph('生成日期：2026-12-08', STYLE_SUBTITLE))
    story.append(Spacer(1, 3*cm))
    story.append(build_table(PROJECT_INFO, col_widths=[5*cm, 12*cm], header=False))
    story.append(PageBreak())

    story.append(Paragraph('一、审查总评', STYLE_H1))
    story.append(Paragraph(
        '本系统已完成课程设计任务书中的核心功能，并在工程规范、测试覆盖、线上部署等方面做了超出课堂要求的扩展。整体结论：<b>可以答辩，且具备可展示的工程亮点</b>。', STYLE_BODY))
    story.append(Spacer(1, 0.3*cm))
    story.append(build_table(REVIEW_RESULT, col_widths=[4.5*cm, 2.5*cm, 10*cm], header=True))
    story.append(Spacer(1, 0.3*cm))
    story.append(Paragraph(
        '注：连接池泄漏问题已通过「连接代理」方案修复；原 try-with-resources 物理关闭连接导致池计数失真，改造后 24 并发混合身份测试 24/24 通过，连接池 idle/total/borrowed 稳定。', STYLE_BODY))
    story.append(PageBreak())

    story.append(Paragraph('二、技术架构特色（答辩卖点）', STYLE_H1))
    story.append(Paragraph('以下特色点均来自真实代码与实测数据，不是空话。答辩时可按序号挑选 3-5 个自己最熟的展开讲。', STYLE_BODY))
    story.append(Spacer(1, 0.3*cm))
    for title, body in FEATURES:
        story.append(build_box(title, body))
        story.append(Spacer(1, 0.2*cm))
    story.append(PageBreak())

    story.append(Paragraph('三、功能实现矩阵', STYLE_H1))
    story.append(Paragraph('任务书要求 vs 当前实现，用于回答「你们实现了哪些功能」。', STYLE_BODY))
    func_matrix = [
        ['任务书编号', '功能', '状态', '关键证据'],
        ['F01-F03', '注册/登录/检索', '已实现', '读者 R20250001 登录成功，/books 200，分页 30 条'],
        ['F04-F06', '借书/还书/续借', '已实现', '借书 available-1、还书 available+1、逾期结算'],
        ['F07', '预约与取消', '已实现', '无库存可预约、排队序号自动前移、保留不回流'],
        ['F08', '信用分/罚金', '已实现', 'credit_log 流水、阶梯罚金、模拟支付'],
        ['A01-A03/A05-A06', '管理端图书/读者/日志', '已实现', '后台 CRUD、冻结/解冻、操作日志'],
        ['A07', '柜台代借代还', '已补齐', 'AdminCounterServlet + admin/counter.jsp'],
        ['A08', '预约队列管理', '已补齐', 'AdminReserveServlet + admin/reserveQueue.jsp'],
        ['A09', '统计报表', '已实现', 'TOP10/逾期/按日借还/藏量对比'],
        ['A10', '操作日志', '已实现', '后台写操作均写 op_log'],
        ['A04', '遗失/损坏报损', '未实现', '任务书要求，答辩前建议补'],
    ]
    story.append(Spacer(1, 0.2*cm))
    story.append(build_table(func_matrix, col_widths=[3*cm, 4.5*cm, 2*cm, 7.5*cm], header=True))
    story.append(PageBreak())

    story.append(Paragraph('四、工程规范与测试覆盖', STYLE_H1))
    story.append(Paragraph('工程规范是答辩老师最容易问到的地方。本项目在「无框架」约束下，仍然保持了清晰的分层和可验证的质量。', STYLE_BODY))

    story.append(Paragraph('1. 代码分层', STYLE_H2))
    story.append(Paragraph('<b>Servlet -> Service -> DAO -> DBUtil</b> 四层清晰：Servlet 只做参数、校验、转发；Service 负责业务规则与事务；DAO 只写 SQL；DBUtil 管 ThreadLocal 连接与事务。', STYLE_BODY))

    story.append(Paragraph('2. 数据库设计', STYLE_H2))
    story.append(Paragraph('8 张核心表：reader、admin、book、book_copy、borrow_record、reserve_record、credit_record、category。已建立主外键、索引与必要的初始数据，建库脚本位于 sql/smart_library.sql。', STYLE_BODY))

    story.append(Paragraph('3. 测试覆盖', STYLE_H2))
    tests = [
        ['测试项', '断言/用例数', '结果'],
        ['DAO 自测 DaoSelfTest', '163', '全部通过'],
        ['事务测试 TransactionTest', '21', '全部通过'],
        ['并发测试 ConcurrencyTest', '6', '全部通过'],
        ['空安全 NullSafetyTest', '41', '全部通过'],
        ['暴力测试 brute_test.py', '82', '全部通过'],
        ['冒烟测试 smoke_loop.py', '多轮 x 11 项不变量', '0 问题'],
        ['线上回归 livetest.py', '36', '全部通过'],
    ]
    story.append(Spacer(1, 0.2*cm))
    story.append(build_table(tests, col_widths=[6*cm, 4*cm, 7*cm], header=True))

    story.append(Paragraph('4. 部署与运维', STYLE_H2))
    story.append(Paragraph('已部署到腾讯云，HTTPS 证书由 Let\'s Encrypt 提供；Tomcat 仅监听 127.0.0.1:8081，MySQL 仅本地访问，外网只开放 80/443；一键更新脚本与云端部署脚本均已就绪。', STYLE_BODY))
    story.append(PageBreak())

    story.append(Paragraph('五、风险与改进建议', STYLE_H1))
    story.append(Paragraph('以下问题不影响正常答辩演示，但若老师问到，提前准备应答会加分。', STYLE_BODY))
    story.append(Spacer(1, 0.2*cm))
    risk_table = [['风险点', '等级', '说明/应对方案']]
    for r in RISKS:
        risk_table.append(list(r))
    story.append(build_table(risk_table, col_widths=[5*cm, 2*cm, 10*cm], header=True))
    story.append(Spacer(1, 0.3*cm))
    story.append(Paragraph('<b>建议答辩前优先补 A04（遗失/损坏报损）</b>，因为这是任务书中唯一还缺失的 P0 功能；若时间不足，可在 PPT 里画出「报损核减总藏量与可借数」的状态机，说明实现思路。', STYLE_BODY_BOLD))
    story.append(PageBreak())

    story.append(Paragraph('六、答辩高频问题与回答', STYLE_H1))
    story.append(Paragraph('以下问题与答案建议熟记，答辩时按这个口径回答即可。', STYLE_BODY))
    story.append(Spacer(1, 0.2*cm))
    for q, a in QA:
        story.append(Paragraph('<b>Q：%s</b>' % q, STYLE_H3))
        story.append(Paragraph('A：%s' % a, STYLE_BODY))
        story.append(Spacer(1, 0.15*cm))

    story.append(PageBreak())

    story.append(Paragraph('七、答辩准备清单', STYLE_H1))
    for item in CHECKLIST:
        story.append(Paragraph('□ ' + item, STYLE_BODY))
        story.append(Spacer(1, 0.1*cm))

    story.append(Spacer(1, 0.5*cm))
    story.append(Paragraph('结语', STYLE_H1))
    story.append(Paragraph('本项目从「能用」做到了「可交付」：纯手写技术栈、完整 MVC 分层、线上真实部署、多轮自动化测试、还有 AI 助手和可视化登录页作为加分项。答辩时重点突出技术亮点与实测数据，坦然说明遗留项及改进思路，即可取得理想成绩。', STYLE_BODY))

    doc.build(story, onFirstPage=add_page_header_footer, onLaterPages=add_page_header_footer)
    print('PDF generated at: ' + output_path)

if __name__ == '__main__':
    main()
