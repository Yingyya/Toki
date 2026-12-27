(() => {
  "use strict";

  const root = document.documentElement;
  const prefersReducedMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  const select = (selector, context = document) => context.querySelector(selector);
  const selectAll = (selector, context = document) => Array.from(context.querySelectorAll(selector));

  const translations = {
    zh: {
      "meta.title": "Toki — 只属于你的离线验证器",
      "meta.description": "Toki 是一款简洁、安全、完全离线的 Android TOTP 验证器。零网络权限、本地密钥加密、加密文件备份，让验证码只属于你。",
      "meta.ogTitle": "Toki — 只属于你的离线验证器",
      "meta.ogDescription": "简洁、安全、完全离线的 Android TOTP 验证器。",
      "meta.locale": "zh_CN",
      "language.target": "EN",
      "language.switch": "切换到英文",
      "a11y.skip": "跳到主要内容",
      "brand.home": "Toki 首页",
      "nav.primary": "主导航",
      "nav.security": "安全",
      "nav.features": "功能",
      "nav.preview": "界面",
      "nav.faq": "问答",
      "nav.mobile": "移动端导航",
      "nav.securityLong": "安全设计",
      "nav.featuresLong": "核心功能",
      "nav.previewLong": "界面预览",
      "nav.faqLong": "常见问题",
      "nav.download": "下载 Toki",
      "cta.get": "获取 Toki",
      "theme.mode": "深色模式",
      "theme.toDark": "切换到深色主题",
      "theme.toLight": "切换到浅色主题",
      "menu.open": "打开导航菜单",
      "menu.close": "关闭导航菜单",
      "hero.title1": "验证码，",
      "hero.title2": "只属于你。",
      "hero.lead": "Toki 是一款简洁、安全、完全离线的 Android TOTP 验证器。密钥在本机加密，验证码在设备生成，不接入云端，也不需要你的账号。",
      "hero.download": "下载 Android 版",
      "hero.security": "探索安全设计",
      "hero.proofAria": "核心特性",
      "hero.proofNetwork": "网络权限",
      "hero.proofEncryption": "本地加密",
      "hero.proofLocal": "本机生成",
      "hero.visualAria": "Toki 账号列表界面预览",
      "hero.imageAlt": "Toki 账号列表，展示多个服务的动态验证码与倒计时",
      "hero.floatNetwork": "零联网",
      "hero.floatLocal": "本机生成",
      "hero.scrollAria": "向下浏览",
      "hero.scrollText": "向下探索",
      "hero.offline": "离线优先",
      "hero.noAccount": "无需账号",
      "hero.noTracking": "无广告追踪",
      "signal.aria": "Toki 使用的标准与技术",
      "signal.languages": "中文 / English",
      "security.title": "安全不是选项，<br>而是底层结构。",
      "security.intro": "Toki 把“可信”写进每一层设计：不申请网络权限，不依赖云服务，密钥在离开应用之前就已经被锁住。",
      "security.zeroAria": "零项网络权限",
      "security.zeroUnit": "项声明的<br>网络权限",
      "security.zeroTitle": "没有云端，也没有后门。",
      "security.zeroBody": "Manifest 明确移除 <code>INTERNET</code> 与 <code>ACCESS_NETWORK_STATE</code>。账号、密钥、验证码与使用记录都不会离开你的设备。",
      "security.zeroCore": "本机处理",
      "security.zeroCloud": "云同步",
      "security.zeroAds": "广告",
      "security.zeroStats": "统计",
      "security.zeroCrash": "崩溃上报",
      "security.zeroCheckPermissions": "不声明网络权限",
      "security.zeroCheckBackup": "禁用系统备份与换机迁移",
      "security.zeroCheckSdk": "无广告、统计或追踪 SDK",
      "security.keystoreTitle": "密钥落盘前，<br>先由 Keystore 上锁。",
      "security.keystoreBody": "用于生成验证码的密钥由 Android Keystore 保护的 AES-256-GCM 密钥加密，明文密钥不会写入数据库。",
      "security.cryptoAria": "密钥保护流程",
      "security.cryptoKey": "密钥",
      "security.privacyTitle": "离开视线，<br>就自动隐藏。",
      "security.privacyBody": "隐藏验证码、限制截图与录屏；开启应用锁后，可用生物识别或设备凭据解锁，并按设定延迟自动锁定。",
      "security.privacyAria": "隐私选项交互演示",
      "security.privacyHide": "隐藏验证码",
      "security.privacyScreenshots": "允许截图",
      "security.privacyAppLock": "应用锁",
      "security.privacyDemo": "交互演示",
      "security.privacyState": "{count} / {total} 项保护已开启",
      "security.backupTitle": "迁移的主动权，<br>始终交还给你。",
      "security.backupBody": "用独立密码导出加密的 <code>.toki</code> 文件。每条记录独立生成 IV 并使用 AES-256-GCM 认证；只有密码验证和全部记录校验通过，才会以事务方式替换现有账号。",
      "security.backupCheckKdf": "PBKDF2 密码派生",
      "security.backupCheckIntegrity": "逐条完整性认证",
      "security.backupCheckAtomic": "原子化恢复",
      "security.backupService": "服务名称",
      "security.backupAccount": "账号",
      "security.backupSecret": "密钥",
      "features.title": "少一点打扰，<br>多一点确定。",
      "features.intro": "没有冗杂配置，也没有社交和增长套路。每一个细节，都为了让验证码来得更快、更稳、更安心。",
      "features.otpTitle": "标准 TOTP，不挑服务",
      "features.otpBody": "支持 SHA-1、SHA-256 与 SHA-512，6 / 7 / 8 位验证码及多种时间周期，并始终显示动态倒计时。",
      "features.otpExample": "示例服务",
      "features.importTitle": "添加账户，只需几秒。",
      "features.importBody": "手动录入、相机扫码，或直接打开 <code>otpauth://</code> 链接。导入前，解析结果总会先交给你确认。",
      "features.importManual": "手动输入",
      "features.importScan": "相机扫码",
      "features.lockTitle": "应用锁，多一道防线。",
      "features.lockBody": "使用生物识别或设备凭据解锁，并在离开应用后按你选择的延迟自动锁定。",
      "features.lockTag": "可选 · 离开后自动锁定",
      "features.backupTitle": ".toki 备份，恢复也有底气。",
      "features.backupBody": "独立密码加密导出；密码错误、文件损坏或内容被篡改时，现有账号不会被清除。",
      "features.backupTag": "流式导出 · 完整性校验",
      "features.bilingualTitle": "完整双语，始终克制。",
      "features.bilingualBody": "原生支持简体中文与 English。没有广告，没有统计，也没有需要注册的账号。",
      "features.bilingualTag": "简体中文 / English",
      "flow.aria": "Toki 使用流程",
      "flow.title": "从添加，到恢复，<br>全程离线完成。",
      "flow.step1Title": "添加账号",
      "flow.step1Body": "手动、扫码或通过链接导入，确认信息后加密写入本机数据库。",
      "flow.step2Title": "本机生成",
      "flow.step2Body": "密钥仅在本机解密，TOTP 离线计算，动态倒计时自动刷新。",
      "flow.step3Title": "加密迁移",
      "flow.step3Body": "需要换机时导出受密码保护的 .toki 文件，验证通过后再恢复。",
      "preview.title": "安静、清晰，<br>每一屏都恰到好处。",
      "preview.intro": "界面沿用 Miuix 的简洁语言，让重要信息自然浮到眼前。点击下方选项，查看真实应用界面。",
      "preview.tabsAria": "应用界面预览",
      "preview.tabHome": "账号列表",
      "preview.tabHomeSub": "所有验证码，一眼看清",
      "preview.tabAdd": "添加账户",
      "preview.tabAddSub": "手动与扫码，两种方式",
      "preview.tabSettings": "安全与备份",
      "preview.tabSettingsSub": "保护、导出与恢复都在这里",
      "preview.tabAbout": "关于 Toki",
      "preview.tabAboutSub": "克制、透明，也有温度",
      "preview.note": "截图中的账号与密钥均为演示数据",
      "preview.hintAria": "切换界面预览",
      "preview.previous": "上一个界面",
      "preview.next": "下一个界面",
      "preview.hint": "点击或使用方向键切换",
      "screen.home.title1": "所有验证码，",
      "screen.home.title2": "一眼看清。",
      "screen.home.description": "常用服务整齐排列，每个账户都带有清晰的动态倒计时与验证码。需要时轻点显示，不想暴露时即时隐藏。",
      "screen.home.tag1": "环形倒计时",
      "screen.home.tag2": "服务图标识别",
      "screen.home.tag3": "验证码隐藏",
      "screen.home.float": "每 30 秒自动更新",
      "screen.home.alt": "Toki 账号列表界面，展示 GitHub、Cloudflare、Google、Microsoft 与 GitLab 的演示验证码",
      "screen.add.title1": "三秒钟，",
      "screen.add.title2": "把账号带进来。",
      "screen.add.description": "手动输入服务名、账号与密钥，或切到扫码页识别二维码。SHA 算法、验证码位数与周期等高级选项按需展开，界面始终保持清爽。",
      "screen.add.tag1": "手动输入",
      "screen.add.tag2": "二维码扫描",
      "screen.add.tag3": "高级 TOTP 参数",
      "screen.add.float": "手动 · 扫码 · 链接",
      "screen.add.alt": "Toki 添加账户界面，可选择手动输入或扫码，并支持展开高级选项",
      "screen.settings.title1": "安全与备份，",
      "screen.settings.title2": "都在一处。",
      "screen.settings.description": "隐藏验证码、限制截图、开启应用锁并设置自动锁定延迟。需要迁移时，用独立密码导出加密文件，或从 .toki 备份中安全恢复。",
      "screen.settings.tag1": "隐藏验证码",
      "screen.settings.tag2": "截图保护",
      "screen.settings.tag3": "加密导入导出",
      "screen.settings.float": "应用锁 · 自动锁定",
      "screen.settings.alt": "Toki 设置界面，包含隐藏验证码、截图保护、应用锁、加密导出与导入",
      "screen.about.title1": "克制、透明，",
      "screen.about.title2": "也有温度。",
      "screen.about.description": "常见问题、隐私说明、联系作者与代码仓库都触手可及。Toki 不把你困在信息流里，而是把需要的信息放在恰当的位置。",
      "screen.about.tag1": "常见问题",
      "screen.about.tag2": "隐私与安全",
      "screen.about.tag3": "联系作者",
      "screen.about.float": "简洁 · 安全 · 离线",
      "screen.about.alt": "Toki 关于页面，提供常见问题、隐私与安全、联系作者、代码仓库和第三方协议入口",
      "faq.title": "在你下载之前，<br>也许还想知道。",
      "faq.intro": "Toki 的边界很清楚：只做本机验证码与加密备份，不替你保存密码，也不依赖任何在线账户。",
      "faq.contact": "还有其他问题？",
      "faq.q1": "Toki 真的完全不需要联网吗？",
      "faq.a1": "是的。应用的 Manifest 明确移除了网络权限，不包含云同步、广告、统计或崩溃上报服务，因此验证码生成、扫码导入和文件备份都可以完全离线完成。",
      "faq.q2": "换手机后，如何迁移账号？",
      "faq.a2": "在旧设备中进入“设置 → 导出账号到文件”，使用独立密码生成加密的 <code>.toki</code> 文件；在新设备中导入并输入同一密码即可恢复。备份只包含账号，不包含应用设置；导入成功后会替换新设备上的全部现有账号。",
      "faq.q3": "忘记备份密码还能找回吗？",
      "faq.a3": "不能。Toki 不保存你的备份密码，也没有任何云端恢复通道，因此无法找回密码。请妥善保管备份文件与密码；即使文件损坏或密码错误，现有账号也不会被清除。",
      "faq.q4": "支持哪些设备与 Android 版本？",
      "faq.a4": "最低支持 Android 13（API 33）。发布构建覆盖 <code>arm64-v8a</code>、<code>armeabi-v7a</code>、<code>x86</code>、<code>x86_64</code> 与 <code>universal</code> APK；大多数现代手机选择 <code>arm64-v8a</code>，不确定架构时选择 <code>universal</code> 即可。",
      "faq.q5": "为什么还需要相机权限？",
      "faq.a5": "相机只用于识别二维码，以便从 <code>otpauth://</code> 二维码中添加账户。相机权限按需申请，你也可以完全不使用扫码，改用手动输入或外部链接导入。",
      "faq.q6": "发现安全问题，应该怎样联系？",
      "faq.a6": "如果问题涉及密钥保护、备份加密或应用锁，请先发送邮件至 <a href=\"mailto:u@yingyya.cn\">u@yingyya.cn</a> 私下联系维护者，不要在公开 Issue、日志或截图中披露真实的 TOTP 密钥、验证码、备份文件或设备凭据。",
      "download.title": "下一条验证码，<br>从 Toki 开始。",
      "download.body": "免费获取最新 Android 版本。所有验证码都在你的设备上生成，不需要注册，也不需要交出数据。",
      "download.github": "前往 GitHub 下载",
      "download.versions": "查看全部版本",
      "download.note": "APK 与版本说明由 GitHub Releases 提供",
      "download.specTitle": "下载前确认",
      "download.specMin": "最低系统",
      "download.specRecommended": "推荐构建",
      "download.specUnknown": "不确定架构",
      "download.specOther": "其他架构",
      "download.specPermissions": "按需权限",
      "download.specCamera": "相机（仅扫码）",
      "download.specFooter": "持续维护 · 完全离线",
      "footer.description": "简洁、安全、完全离线的 Android TOTP 验证器。",
      "footer.navAria": "页脚导航",
      "footer.security": "安全设计",
      "footer.features": "核心功能",
      "footer.preview": "界面预览",
      "footer.faq": "常见问题",
      "footer.githubAria": "GitHub 仓库",
      "footer.cnbAria": "CNB 仓库",
      "footer.emailAria": "发送邮件",
      "footer.rights": "保留所有权利。",
      "footer.disclaimer": "应用内展示的服务名称与徽标归其各自权利人所有，仅用于标识对应服务。",
      "footer.backToTop": "返回页面顶部",
    },
    en: {
      "meta.title": "Toki — Your offline authenticator",
      "meta.description": "Toki is a clean, secure, fully offline Android TOTP authenticator with zero network permissions, on-device key encryption, and password-protected backups.",
      "meta.ogTitle": "Toki — Your offline authenticator",
      "meta.ogDescription": "A clean, secure, fully offline Android TOTP authenticator.",
      "meta.locale": "en_US",
      "language.target": "中文",
      "language.switch": "Switch to Chinese",
      "a11y.skip": "Skip to main content",
      "brand.home": "Toki home",
      "nav.primary": "Primary navigation",
      "nav.security": "Security",
      "nav.features": "Features",
      "nav.preview": "Preview",
      "nav.faq": "FAQ",
      "nav.mobile": "Mobile navigation",
      "nav.securityLong": "Security",
      "nav.featuresLong": "Features",
      "nav.previewLong": "Preview",
      "nav.faqLong": "FAQ",
      "nav.download": "Download Toki",
      "cta.get": "Get Toki",
      "theme.mode": "Dark mode",
      "theme.toDark": "Switch to dark theme",
      "theme.toLight": "Switch to light theme",
      "menu.open": "Open navigation menu",
      "menu.close": "Close navigation menu",
      "hero.title1": "Your codes,",
      "hero.title2": "truly yours.",
      "hero.lead": "Toki is a clean, secure, fully offline Android TOTP authenticator. Keys are encrypted on your device, codes are generated locally, and nothing ever leaves your phone.",
      "hero.download": "Download for Android",
      "hero.security": "Explore security",
      "hero.proofAria": "Core features",
      "hero.proofNetwork": "network permissions",
      "hero.proofEncryption": "on-device encryption",
      "hero.proofLocal": "locally generated",
      "hero.visualAria": "Preview of Toki's accounts screen",
      "hero.imageAlt": "Toki account list showing live codes and countdowns for multiple services",
      "hero.floatNetwork": "Zero network",
      "hero.floatLocal": "On-device",
      "hero.scrollAria": "Scroll to explore",
      "hero.scrollText": "Explore below",
      "hero.offline": "Offline first",
      "hero.noAccount": "No account",
      "hero.noTracking": "No ad tracking",
      "signal.aria": "Standards and technologies used by Toki",
      "signal.languages": "Chinese / English",
      "security.title": "Security isn't an option.<br>It's the foundation.",
      "security.intro": "Trust is built into every layer of Toki: no network permissions, no cloud dependency, and keys locked before they ever reach disk.",
      "security.zeroAria": "Zero network permissions",
      "security.zeroUnit": "declared<br>network permissions",
      "security.zeroTitle": "No cloud. No back doors.",
      "security.zeroBody": "The manifest explicitly removes <code>INTERNET</code> and <code>ACCESS_NETWORK_STATE</code>. Accounts, keys, codes, and usage history never leave your device.",
      "security.zeroCore": "Processed locally",
      "security.zeroCloud": "Cloud sync",
      "security.zeroAds": "Ads",
      "security.zeroStats": "Analytics",
      "security.zeroCrash": "Crash reports",
      "security.zeroCheckPermissions": "No network permissions declared",
      "security.zeroCheckBackup": "System backup and device transfer disabled",
      "security.zeroCheckSdk": "No ads, analytics, or tracking SDKs",
      "security.keystoreTitle": "Keys are locked by<br>Keystore before storage.",
      "security.keystoreBody": "Secrets used to generate codes are encrypted with an AES-256-GCM key protected by Android Keystore. Plaintext secrets are never written to the database.",
      "security.cryptoAria": "Key protection flow",
      "security.cryptoKey": "Key",
      "security.privacyTitle": "Out of sight.<br>Automatically hidden.",
      "security.privacyBody": "Hide codes and block screenshots or screen recording. With App Lock enabled, unlock with biometrics or your device credential and relock automatically after your chosen delay.",
      "security.privacyAria": "Interactive privacy controls",
      "security.privacyHide": "Hide codes",
      "security.privacyScreenshots": "Allow screenshots",
      "security.privacyAppLock": "App Lock",
      "security.privacyDemo": "Interactive demo",
      "security.privacyState": "{count} / {total} protections active",
      "security.backupTitle": "You stay in control,<br>even when you switch phones.",
      "security.backupBody": "Export an encrypted <code>.toki</code> file protected by a separate password. Each record gets its own IV and AES-256-GCM authentication; existing accounts are replaced transactionally only after the password and every record pass verification.",
      "security.backupCheckKdf": "PBKDF2 key derivation",
      "security.backupCheckIntegrity": "Per-record integrity authentication",
      "security.backupCheckAtomic": "Atomic restore",
      "security.backupService": "Service",
      "security.backupAccount": "Account",
      "security.backupSecret": "Secret",
      "features.title": "Less noise.<br>More certainty.",
      "features.intro": "No maze of settings, no social features, and no growth tricks. Every detail is designed to make codes faster, steadier, and easier to trust.",
      "features.otpTitle": "Standard TOTP, any service",
      "features.otpBody": "Supports SHA-1, SHA-256, and SHA-512, 6 / 7 / 8-digit codes, and multiple time periods, always with a live countdown.",
      "features.otpExample": "Example service",
      "features.importTitle": "Add an account in seconds.",
      "features.importBody": "Enter details manually, scan with the camera, or open an <code>otpauth://</code> link directly. You always review the parsed result before importing.",
      "features.importManual": "Manual entry",
      "features.importScan": "Scan QR code",
      "features.lockTitle": "App Lock adds another layer.",
      "features.lockBody": "Unlock with biometrics or your device credential, then automatically relock after the delay you choose.",
      "features.lockTag": "Optional · Auto-lock when away",
      "features.backupTitle": ".toki backup you can trust.",
      "features.backupBody": "Export with a separate password. A wrong password, damaged file, or tampered content never wipes your existing accounts.",
      "features.backupTag": "Streaming export · Integrity checks",
      "features.bilingualTitle": "Fully bilingual. Quietly done.",
      "features.bilingualBody": "Native support for Simplified Chinese and English. No ads, no analytics, and no account to register.",
      "features.bilingualTag": "Chinese / English",
      "flow.aria": "How Toki works",
      "flow.title": "Add, generate, recover.<br>All offline.",
      "flow.step1Title": "Add an account",
      "flow.step1Body": "Enter it manually, scan a QR code, or import a link. Review the details, then encrypt them into the local database.",
      "flow.step2Title": "Generate on-device",
      "flow.step2Body": "Secrets are decrypted only on your device. TOTP is calculated offline with a live countdown.",
      "flow.step3Title": "Move securely",
      "flow.step3Body": "When switching phones, export a password-protected .toki file, verify it, then restore.",
      "preview.title": "Quiet, clear,<br>and right on every screen.",
      "preview.intro": "The interface follows Miuix's calm visual language, bringing what matters forward. Choose a tab to explore the real app.",
      "preview.tabsAria": "App interface preview",
      "preview.tabHome": "Accounts",
      "preview.tabHomeSub": "Every code at a glance",
      "preview.tabAdd": "Add account",
      "preview.tabAddSub": "Manual or QR scan",
      "preview.tabSettings": "Security & backup",
      "preview.tabSettingsSub": "Protection, export, and restore in one place",
      "preview.tabAbout": "About Toki",
      "preview.tabAboutSub": "Restrained, transparent, and human",
      "preview.note": "Accounts and secrets shown in screenshots are demo data",
      "preview.hintAria": "Change interface preview",
      "preview.previous": "Previous screen",
      "preview.next": "Next screen",
      "preview.hint": "Click or use the arrow keys",
      "screen.home.title1": "Every code,",
      "screen.home.title2": "at a glance.",
      "screen.home.description": "Common services are arranged neatly, each with a clear live countdown and code. Reveal a code when needed, or hide it instantly when someone is looking.",
      "screen.home.tag1": "Circular countdown",
      "screen.home.tag2": "Service icons",
      "screen.home.tag3": "Hide codes",
      "screen.home.float": "Refreshes every 30 seconds",
      "screen.home.alt": "Toki accounts screen showing live codes and countdowns for GitHub, Cloudflare, Google, Microsoft, and GitLab",
      "screen.add.title1": "Bring accounts in,",
      "screen.add.title2": "in seconds.",
      "screen.add.description": "Enter a service, account, and secret manually, or scan a QR code. Advanced SHA, digit count, and period options stay out of the way until you need them.",
      "screen.add.tag1": "Manual entry",
      "screen.add.tag2": "QR scanning",
      "screen.add.tag3": "Advanced TOTP options",
      "screen.add.float": "Manual · QR · Link",
      "screen.add.alt": "Toki add-account screen with manual entry and QR scan options",
      "screen.settings.title1": "Security and backup,",
      "screen.settings.title2": "all in one place.",
      "screen.settings.description": "Hide codes, block screenshots, enable App Lock, and choose an auto-lock delay. Export an encrypted file or restore safely from a .toki backup when you move.",
      "screen.settings.tag1": "Hide codes",
      "screen.settings.tag2": "Screenshot protection",
      "screen.settings.tag3": "Encrypted import & export",
      "screen.settings.float": "App Lock · Auto-lock",
      "screen.settings.alt": "Toki settings screen with code hiding, screenshot protection, App Lock, encrypted export, and import",
      "screen.about.title1": "Restrained, transparent,",
      "screen.about.title2": "and human.",
      "screen.about.description": "Help, privacy, contact, and source code are always within reach. Toki never traps you in a feed; it puts what you need exactly where it belongs.",
      "screen.about.tag1": "Help & FAQ",
      "screen.about.tag2": "Privacy & security",
      "screen.about.tag3": "Contact",
      "screen.about.float": "Simple · Secure · Offline",
      "screen.about.alt": "Toki About screen with links to help, privacy, contact, source code, and licenses",
      "faq.title": "A few things worth knowing<br>before you download.",
      "faq.intro": "Toki's boundaries are clear: it handles local codes and encrypted backups, never stores your passwords, and does not depend on an online account.",
      "faq.contact": "Still have questions?",
      "faq.q1": "Does Toki really work without any network connection?",
      "faq.a1": "Yes. The app manifest explicitly removes network permissions and includes no cloud sync, ads, analytics, or crash reporting. Codes, QR scanning, and backups all work fully offline.",
      "faq.q2": "How do I move accounts to a new phone?",
      "faq.a2": "On the old device, open Settings → Export accounts to file and create an encrypted <code>.toki</code> file with a separate password. On the new device, import the file and enter the same password. Backups contain accounts but not app settings; a successful import replaces every existing account on the new device.",
      "faq.q3": "Can I recover a forgotten backup password?",
      "faq.a3": "No. Toki does not store backup passwords and has no cloud recovery path, so the password cannot be recovered. Keep both the backup file and password safe. A damaged file or wrong password never clears your existing accounts.",
      "faq.q4": "Which devices and Android versions are supported?",
      "faq.a4": "Android 13 (API 33) or newer is required. Release builds include <code>arm64-v8a</code>, <code>armeabi-v7a</code>, <code>x86</code>, <code>x86_64</code>, and <code>universal</code> APKs. Most modern phones should use <code>arm64-v8a</code>; choose <code>universal</code> if you are unsure.",
      "faq.q5": "Why does Toki need camera permission?",
      "faq.a5": "The camera is used only to recognize QR codes and add accounts from <code>otpauth://</code> codes. Permission is requested when needed, and you can skip scanning entirely by entering accounts manually or importing a link.",
      "faq.q6": "How should I report a security issue?",
      "faq.a6": "If an issue involves key protection, backup encryption, or App Lock, email <a href=\"mailto:u@yingyya.cn\">u@yingyya.cn</a> privately instead of opening a public issue. Never share real TOTP secrets, codes, backup files, or device credentials in issues, logs, or screenshots.",
      "download.title": "Your next code<br>starts with Toki.",
      "download.body": "Get the latest Android release for free. Every code is generated on your device—no registration, no data handoff.",
      "download.github": "Download from GitHub",
      "download.versions": "View all releases",
      "download.note": "APKs and release notes are published on GitHub Releases",
      "download.specTitle": "Before you download",
      "download.specMin": "Minimum OS",
      "download.specRecommended": "Recommended build",
      "download.specUnknown": "Not sure which build",
      "download.specOther": "Other architectures",
      "download.specPermissions": "Optional permission",
      "download.specCamera": "Camera (QR scan only)",
      "download.specFooter": "Actively maintained · Fully offline",
      "footer.description": "A clean, secure, fully offline Android TOTP authenticator.",
      "footer.navAria": "Footer navigation",
      "footer.security": "Security",
      "footer.features": "Features",
      "footer.preview": "Preview",
      "footer.faq": "FAQ",
      "footer.githubAria": "GitHub repository",
      "footer.cnbAria": "CNB repository",
      "footer.emailAria": "Send email",
      "footer.rights": "All rights reserved.",
      "footer.disclaimer": "Service names and logos shown in the app belong to their respective owners and are used only to identify those services.",
      "footer.backToTop": "Back to top",
    },
  };

  const normalizeLanguage = (value) => {
    const normalized = String(value ?? "").trim().toLowerCase();
    if (normalized.startsWith("zh")) {
      return "zh";
    }
    if (normalized.startsWith("en")) {
      return "en";
    }
    return null;
  };

  const getSavedLanguage = () => {
    try {
      return normalizeLanguage(localStorage.getItem("toki-language"));
    } catch (error) {
      void error;
      return null;
    }
  };

  const getLanguageFromQuery = () => {
    try {
      return normalizeLanguage(new URLSearchParams(window.location.search).get("lang"));
    } catch (error) {
      void error;
      return null;
    }
  };

  const detectBrowserLanguage = () => {
    const candidates =
      Array.isArray(navigator.languages) && navigator.languages.length > 0
        ? navigator.languages
        : [navigator.language];
    for (const candidate of candidates) {
      const language = normalizeLanguage(candidate);
      if (language) {
        return language;
      }
    }
    return "en";
  };

  let currentLanguage =
    normalizeLanguage(root.dataset.language) ||
    getLanguageFromQuery() ||
    getSavedLanguage() ||
    detectBrowserLanguage();

  const t = (key, values = {}) => {
    const template = translations[currentLanguage]?.[key] ?? translations.zh[key] ?? key;
    return template.replace(/\{(\w+)\}/g, (match, name) =>
      Object.hasOwn(values, name) ? String(values[name]) : match,
    );
  };

  const findDirectTextNode = (element) =>
    Array.from(element.childNodes)
      .reverse()
      .find((node) => node.nodeType === Node.TEXT_NODE && node.nodeValue.trim());

  const syncDocumentMetadata = () => {
    document.title = t("meta.title");
    const metadata = [
      ['meta[name="description"]', "meta.description"],
      ['meta[property="og:title"]', "meta.ogTitle"],
      ['meta[property="og:description"]', "meta.ogDescription"],
      ['meta[property="og:locale"]', "meta.locale"],
      ['meta[name="twitter:title"]', "meta.ogTitle"],
      ['meta[name="twitter:description"]', "meta.ogDescription"],
    ];
    metadata.forEach(([selector, key]) => {
      select(selector)?.setAttribute("content", t(key));
    });
  };

  const applyStaticTranslations = () => {
    root.dataset.language = currentLanguage;
    root.lang = currentLanguage === "zh" ? "zh-CN" : "en";

    selectAll("[data-i18n]").forEach((element) => {
      const value = translations[currentLanguage]?.[element.dataset.i18n];
      if (typeof value === "string") {
        element.textContent = value;
      }
    });

    selectAll("[data-i18n-html]").forEach((element) => {
      const value = translations[currentLanguage]?.[element.dataset.i18nHtml];
      if (typeof value === "string") {
        element.innerHTML = value;
      }
    });

    selectAll("[data-i18n-text]").forEach((element) => {
      const value = translations[currentLanguage]?.[element.dataset.i18nText];
      const textNode = findDirectTextNode(element);
      if (typeof value === "string" && textNode) {
        textNode.nodeValue = value;
      }
    });

    selectAll("[data-i18n-attr]").forEach((element) => {
      element.dataset.i18nAttr.split(";").forEach((mapping) => {
        const [attribute, key] = mapping.split(":");
        const value = translations[currentLanguage]?.[key];
        if (attribute && typeof value === "string") {
          element.setAttribute(attribute, value);
        }
      });
    });

    syncDocumentMetadata();
  };

  applyStaticTranslations();

  const year = select("#year");
  if (year) {
    year.textContent = String(new Date().getFullYear());
  }

  const languageToggle = select(".language-toggle");
  const themeToggle = select(".theme-toggle");
  const themeMeta = select('meta[name="theme-color"]');
  const mobileViewport = window.matchMedia("(max-width: 920px)");
  const systemThemeQuery = window.matchMedia("(prefers-color-scheme: dark)");

  const getSavedTheme = () => {
    try {
      const savedTheme = localStorage.getItem("toki-theme");
      return savedTheme === "light" || savedTheme === "dark" ? savedTheme : null;
    } catch (error) {
      void error;
      return null;
    }
  };

  const syncThemeUi = () => {
    const isDark = root.dataset.theme === "dark";
    if (themeToggle) {
      const label = t(isDark ? "theme.toLight" : "theme.toDark");
      themeToggle.setAttribute("aria-checked", String(isDark));
      themeToggle.setAttribute("aria-label", t("theme.mode"));
      themeToggle.title = label;
    }
    if (themeMeta) {
      themeMeta.setAttribute("content", isDark ? "#090c1b" : "#f7f8fc");
    }
  };

  syncThemeUi();

  themeToggle?.addEventListener("click", () => {
    const nextTheme = root.dataset.theme === "dark" ? "light" : "dark";
    root.dataset.theme = nextTheme;
    try {
      localStorage.setItem("toki-theme", nextTheme);
    } catch (error) {
      void error;
    }
    syncThemeUi();
  });

  systemThemeQuery.addEventListener("change", (event) => {
    if (getSavedTheme() === null) {
      root.dataset.theme = event.matches ? "dark" : "light";
      syncThemeUi();
    }
  });

  window.addEventListener("storage", (event) => {
    if (event.key !== "toki-theme") {
      return;
    }
    if (event.newValue === "light" || event.newValue === "dark") {
      root.dataset.theme = event.newValue;
    } else if (getSavedTheme() === null) {
      root.dataset.theme = systemThemeQuery.matches ? "dark" : "light";
    }
    syncThemeUi();
  });

  const header = select("#site-header");
  const menuToggle = select(".menu-toggle");
  const mobileNav = select("#mobile-nav");
  const backToTop = select("#back-to-top");
  let scrollFrame = 0;

  const updateHeader = () => {
    const scrollPosition = window.scrollY;
    const scrollableHeight = Math.max(0, document.documentElement.scrollHeight - window.innerHeight);
    const scrollProgress = scrollableHeight > 0 ? Math.min(1, scrollPosition / scrollableHeight) : 0;
    header?.classList.toggle("is-scrolled", scrollPosition > 14);
    header?.style.setProperty("--scroll-progress", scrollProgress.toFixed(4));
    backToTop?.classList.toggle("is-visible", scrollPosition > 640);
    scrollFrame = 0;
  };

  const requestHeaderUpdate = () => {
    if (scrollFrame) {
      return;
    }
    scrollFrame = window.requestAnimationFrame(updateHeader);
  };

  updateHeader();
  window.addEventListener("scroll", requestHeaderUpdate, { passive: true });
  window.addEventListener("resize", requestHeaderUpdate);

  const setMenuState = (isOpen) => {
    if (!header || !menuToggle) {
      return;
    }
    header.classList.toggle("menu-open", isOpen);
    menuToggle.setAttribute("aria-expanded", String(isOpen));
    menuToggle.setAttribute("aria-label", t(isOpen ? "menu.close" : "menu.open"));
    menuToggle.title = t(isOpen ? "menu.close" : "menu.open");
  };

  menuToggle?.addEventListener("click", () => {
    const isOpen = !header.classList.contains("menu-open");
    setMenuState(isOpen);
  });

  selectAll("a", mobileNav ?? document).forEach((link) => {
    link.addEventListener("click", () => setMenuState(false));
  });

  document.addEventListener("click", (event) => {
    if (!header?.classList.contains("menu-open")) {
      return;
    }
    if (!header.contains(event.target)) {
      setMenuState(false);
    }
  });

  document.addEventListener("keydown", (event) => {
    if (event.key === "Escape" && header?.classList.contains("menu-open")) {
      setMenuState(false);
      menuToggle?.focus();
    }
  });

  mobileViewport.addEventListener("change", (event) => {
    if (!event.matches) {
      setMenuState(false);
    }
  });

  const revealElements = selectAll(".reveal");
  const addRevealDelays = (selector, step, limit) => {
    selectAll(selector).forEach((element, index) => {
      const delay = Math.min(index % limit, limit - 1) * step;
      element.style.setProperty("--reveal-delay", `${delay}ms`);
    });
  };

  addRevealDelays(".hero-copy > .reveal", 85, 6);
  addRevealDelays(".security-grid > .reveal", 80, 4);
  addRevealDelays(".feature-grid > .reveal", 75, 4);
  addRevealDelays(".flow-panel", 0, 1);

  if (prefersReducedMotion || !("IntersectionObserver" in window)) {
    revealElements.forEach((element) => element.classList.add("is-visible"));
  } else {
    const revealObserver = new IntersectionObserver(
      (entries, observer) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            entry.target.classList.add("is-visible");
            observer.unobserve(entry.target);
          }
        });
      },
      {
        rootMargin: "0px 0px -8% 0px",
        threshold: 0.12,
      },
    );

    revealElements.forEach((element) => revealObserver.observe(element));
  }

  const navLinks = selectAll("[data-nav-link]");
  const observedSections = navLinks
    .map((link) => select(link.getAttribute("href")))
    .filter(Boolean);

  if ("IntersectionObserver" in window && observedSections.length > 0) {
    const sectionObserver = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (!entry.isIntersecting) {
            return;
          }
          navLinks.forEach((link) => {
            const isCurrent = link.getAttribute("href") === `#${entry.target.id}`;
            if (isCurrent) {
              link.setAttribute("aria-current", "true");
            } else {
              link.removeAttribute("aria-current");
            }
          });
        });
      },
      {
        rootMargin: "-34% 0px -58% 0px",
        threshold: 0,
      },
    );

    observedSections.forEach((section) => sectionObserver.observe(section));
  }

  const timerRing = select("#hero-timer-ring");
  const timerValue = select("#hero-timer-value");
  const featureTimerRing = select(".demo-ring");
  const featureTimerValue = select(".otp-demo-timer span");
  const timerRadius = 18;
  const timerCircumference = 2 * Math.PI * timerRadius;
  const featureTimerRadius = 22;
  const featureTimerCircumference = 2 * Math.PI * featureTimerRadius;
  const timerPeriod = 30;

  const updateDemoTimer = () => {
    const elapsed = Math.floor(Date.now() / 1000) % timerPeriod;
    const remaining = timerPeriod - elapsed;
    if (timerValue) {
      timerValue.textContent = String(remaining);
    }
    if (timerRing) {
      timerRing.style.strokeDasharray = String(timerCircumference);
      timerRing.style.strokeDashoffset = String(timerCircumference * (1 - remaining / timerPeriod));
    }
    if (featureTimerValue) {
      featureTimerValue.textContent = String(remaining);
    }
    if (featureTimerRing) {
      featureTimerRing.style.strokeDasharray = String(featureTimerCircumference);
      featureTimerRing.style.strokeDashoffset = String(
        featureTimerCircumference * (1 - remaining / timerPeriod),
      );
    }
  };

  updateDemoTimer();
  window.setInterval(updateDemoTimer, 1000);

  const screenData = {
    home: {
      src: { zh: "assets/home.webp", en: "assets/home.webp" },
      fallback: { zh: "assets/home.png", en: "assets/home.png" },
      altKey: "screen.home.alt",
      counter: "01 / 04",
      titleKeys: ["screen.home.title1", "screen.home.title2"],
      descriptionKey: "screen.home.description",
      tagKeys: ["screen.home.tag1", "screen.home.tag2", "screen.home.tag3"],
      floatIcon: "#i-clock",
      floatLabel: "REFRESH",
      floatValueKey: "screen.home.float",
    },
    add: {
      src: { zh: "assets/add-account.webp", en: "assets/add-account-en.webp" },
      fallback: { zh: "assets/add-account.png", en: "assets/add-account-en.png" },
      altKey: "screen.add.alt",
      counter: "02 / 04",
      titleKeys: ["screen.add.title1", "screen.add.title2"],
      descriptionKey: "screen.add.description",
      tagKeys: ["screen.add.tag1", "screen.add.tag2", "screen.add.tag3"],
      floatIcon: "#i-scan",
      floatLabel: "ADD ACCOUNT",
      floatValueKey: "screen.add.float",
    },
    settings: {
      src: { zh: "assets/settings.webp", en: "assets/settings-en.webp" },
      fallback: { zh: "assets/settings.png", en: "assets/settings-en.png" },
      altKey: "screen.settings.alt",
      counter: "03 / 04",
      titleKeys: ["screen.settings.title1", "screen.settings.title2"],
      descriptionKey: "screen.settings.description",
      tagKeys: ["screen.settings.tag1", "screen.settings.tag2", "screen.settings.tag3"],
      floatIcon: "#i-lock",
      floatLabel: "SECURITY",
      floatValueKey: "screen.settings.float",
    },
    about: {
      src: { zh: "assets/about.webp", en: "assets/about-en.webp" },
      fallback: { zh: "assets/about.png", en: "assets/about-en.png" },
      altKey: "screen.about.alt",
      counter: "04 / 04",
      titleKeys: ["screen.about.title1", "screen.about.title2"],
      descriptionKey: "screen.about.description",
      tagKeys: ["screen.about.tag1", "screen.about.tag2", "screen.about.tag3"],
      floatIcon: "#i-shield",
      floatLabel: "ABOUT TOKI",
      floatValueKey: "screen.about.float",
    },
  };

  const showcasePanel = select("#showcase-panel");
  const showcaseTabs = selectAll(".showcase-tab");
  const screenNavButtons = selectAll("[data-showcase-direction]");
  const screenSource = select("#screen-source");
  const screenImage = select("#screen-image");
  const screenCounter = select("#screen-counter");
  const screenTitle = select("#screen-title");
  const screenDescription = select("#screen-description");
  const screenTags = select("#screen-tags");
  const screenFloatUse = select("#screen-float-icon use");
  const screenFloatLabel = select("#screen-float-label");
  const screenFloatValue = select("#screen-float-value");

  let activeScreen = "home";
  let switchSequence = 0;
  let switchTimer = 0;

  const previewSection = select("#preview");
  let preloadedLanguage = null;

  const preloadScreens = () => {
    if (preloadedLanguage === currentLanguage) {
      return;
    }
    preloadedLanguage = currentLanguage;
    Object.values(screenData).forEach((screen) => {
      const preloadImage = new Image();
      preloadImage.src = screen.src[currentLanguage];
    });
  };

  if ("IntersectionObserver" in window && previewSection) {
    const preloadObserver = new IntersectionObserver(
      (entries, observer) => {
        if (entries.some((entry) => entry.isIntersecting)) {
          preloadScreens();
          observer.disconnect();
        }
      },
      { rootMargin: "600px 0px" },
    );
    preloadObserver.observe(previewSection);
  } else if ("requestIdleCallback" in window) {
    window.requestIdleCallback(preloadScreens, { timeout: 2500 });
  } else {
    window.setTimeout(preloadScreens, 1200);
  }

  const renderScreen = (screenKey) => {
    const screen = screenData[screenKey];
    if (!screen) {
      return;
    }
    if (screenSource) {
      screenSource.srcset = screen.src[currentLanguage];
    }
    if (screenImage) {
      screenImage.src = screen.fallback[currentLanguage];
      screenImage.alt = t(screen.altKey);
    }
    if (screenCounter) {
      screenCounter.textContent = screen.counter;
    }
    if (screenTitle) {
      screenTitle.replaceChildren(
        t(screen.titleKeys[0]),
        document.createElement("br"),
        t(screen.titleKeys[1]),
      );
    }
    if (screenDescription) {
      screenDescription.textContent = t(screen.descriptionKey);
    }
    if (screenTags) {
      screenTags.replaceChildren(
        ...screen.tagKeys.map((tagKey) => {
          const item = document.createElement("li");
          item.textContent = t(tagKey);
          return item;
        }),
      );
    }
    screenFloatUse?.setAttribute("href", screen.floatIcon);
    if (screenFloatLabel) {
      screenFloatLabel.textContent = screen.floatLabel;
    }
    if (screenFloatValue) {
      screenFloatValue.textContent = t(screen.floatValueKey);
    }
  };

  const selectScreen = (screenKey, { focusTab = null } = {}) => {
    const nextTab = showcaseTabs.find((tab) => tab.dataset.screen === screenKey);
    if (!nextTab || !showcasePanel || !screenData[screenKey]) {
      return;
    }

    showcaseTabs.forEach((tab) => {
      const isSelected = tab === nextTab;
      tab.classList.toggle("is-active", isSelected);
      tab.setAttribute("aria-selected", String(isSelected));
      tab.tabIndex = isSelected ? 0 : -1;
    });
    showcasePanel.setAttribute("aria-labelledby", nextTab.id);

    if (focusTab) {
      focusTab.focus();
    }

    if (screenKey === activeScreen) {
      return;
    }

    activeScreen = screenKey;
    switchSequence += 1;
    const sequence = switchSequence;
    window.clearTimeout(switchTimer);

    if (prefersReducedMotion) {
      renderScreen(screenKey);
      return;
    }

    showcasePanel.classList.add("is-switching");
    switchTimer = window.setTimeout(() => {
      if (sequence !== switchSequence) {
        return;
      }
      renderScreen(screenKey);
      window.requestAnimationFrame(() => {
        showcasePanel.classList.remove("is-switching");
      });
    }, 150);
  };

  const selectRelativeScreen = (direction, options) => {
    const currentIndex = showcaseTabs.findIndex((tab) => tab.dataset.screen === activeScreen);
    if (currentIndex < 0 || showcaseTabs.length === 0) {
      return;
    }
    const nextIndex = (currentIndex + direction + showcaseTabs.length) % showcaseTabs.length;
    selectScreen(showcaseTabs[nextIndex].dataset.screen, options);
  };

  showcaseTabs.forEach((tab, index) => {
    tab.addEventListener("click", () => selectScreen(tab.dataset.screen));
    tab.addEventListener("keydown", (event) => {
      let nextIndex = index;
      if (event.key === "ArrowDown" || event.key === "ArrowRight") {
        nextIndex = (index + 1) % showcaseTabs.length;
      } else if (event.key === "ArrowUp" || event.key === "ArrowLeft") {
        nextIndex = (index - 1 + showcaseTabs.length) % showcaseTabs.length;
      } else if (event.key === "Home") {
        nextIndex = 0;
      } else if (event.key === "End") {
        nextIndex = showcaseTabs.length - 1;
      } else {
        return;
      }
      event.preventDefault();
      const nextTab = showcaseTabs[nextIndex];
      selectScreen(nextTab.dataset.screen, { focusTab: nextTab });
    });
  });

  screenNavButtons.forEach((button) => {
    button.addEventListener("click", () => {
      selectRelativeScreen(Number(button.dataset.showcaseDirection));
    });
  });

  previewSection?.addEventListener("keydown", (event) => {
    if (
      event.defaultPrevented ||
      event.altKey ||
      event.ctrlKey ||
      event.metaKey ||
      (event.target instanceof Element && event.target.closest(".showcase-tab")) ||
      (event.key !== "ArrowLeft" && event.key !== "ArrowRight")
    ) {
      return;
    }
    event.preventDefault();
    selectRelativeScreen(event.key === "ArrowRight" ? 1 : -1);
  });

  const privacyControls = selectAll("[data-privacy-control]");
  const privacyState = select("#privacy-state");

  const updatePrivacyState = () => {
    let protectedCount = 0;
    privacyControls.forEach((control) => {
      const enabled = control.getAttribute("aria-checked") === "true";
      const switchVisual = select(".fake-switch", control);
      switchVisual?.classList.toggle("is-on", enabled);
      const protectsWhenOff = control.dataset.protectWhen === "off";
      const isProtected = protectsWhenOff ? !enabled : enabled;
      if (isProtected) {
        protectedCount += 1;
      }
    });
    if (privacyState) {
      privacyState.textContent = t("security.privacyState", {
        count: protectedCount,
        total: privacyControls.length,
      });
    }
  };

  privacyControls.forEach((control) => {
    control.addEventListener("click", () => {
      const nextState = control.getAttribute("aria-checked") !== "true";
      control.setAttribute("aria-checked", String(nextState));
      updatePrivacyState();
    });
  });

  updatePrivacyState();

  const faqItems = selectAll(".faq-list details");
  faqItems.forEach((item) => {
    item.addEventListener("toggle", () => {
      if (!item.open) {
        return;
      }
      faqItems.forEach((otherItem) => {
        if (otherItem !== item && otherItem.open) {
          otherItem.open = false;
        }
      });
    });
  });

  const syncMenuUi = () => {
    if (!menuToggle) {
      return;
    }
    const isOpen = Boolean(header?.classList.contains("menu-open"));
    const label = t(isOpen ? "menu.close" : "menu.open");
    menuToggle.setAttribute("aria-label", label);
    menuToggle.title = label;
  };

  const applyLanguage = (language, { persist = false, updateQuery = false } = {}) => {
    const normalized = normalizeLanguage(language) || "en";
    currentLanguage = normalized;

    if (persist) {
      try {
        localStorage.setItem("toki-language", normalized);
      } catch (error) {
        void error;
      }
    }

    if (updateQuery) {
      try {
        const url = new URL(window.location.href);
        if (url.searchParams.has("lang")) {
          url.searchParams.set("lang", normalized);
          window.history.replaceState(null, "", url);
        }
      } catch (error) {
        void error;
      }
    }

    applyStaticTranslations();
    syncThemeUi();
    syncMenuUi();
    updatePrivacyState();
    window.clearTimeout(switchTimer);
    showcasePanel?.classList.remove("is-switching");
    const shouldPreloadScreens = preloadedLanguage !== null;
    preloadedLanguage = null;
    if (shouldPreloadScreens) {
      preloadScreens();
    }
    renderScreen(activeScreen);
  };

  languageToggle?.addEventListener("click", () => {
    applyLanguage(currentLanguage === "zh" ? "en" : "zh", {
      persist: true,
      updateQuery: true,
    });
  });

  window.addEventListener("languagechange", () => {
    if (getSavedLanguage() === null && getLanguageFromQuery() === null) {
      applyLanguage(detectBrowserLanguage());
    }
  });

  window.addEventListener("storage", (event) => {
    if (event.key !== "toki-language") {
      return;
    }
    const nextLanguage =
      getLanguageFromQuery() ||
      normalizeLanguage(event.newValue) ||
      detectBrowserLanguage();
    applyLanguage(nextLanguage);
  });

  applyLanguage(currentLanguage);
})();
