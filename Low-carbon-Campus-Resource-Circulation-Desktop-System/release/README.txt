循环校园 · Resource Loop
低碳校园资源循环流转桌面系统 v1.0（迭代 4 交付）

一、运行环境
  需要 Java 17 或更高版本（JRE 即可）。检查命令：java -version
  如果显示 Java 8 / 11，请安装 JDK 17+，或把 JAVA_HOME 指向 JDK 17；
  start.bat 会自动查找常见安装路径（如 D:\Java\jdk-17*）。

二、启动
  Windows：双击 start.bat
  macOS/Linux：chmod +x start.sh && ./start.sh
  或直接执行：java -jar campus-recycle.jar

  启动后浏览器会自动打开工作台；若没有自动打开，请访问控制台输出的
  http://127.0.0.1:<端口>/

三、常用参数
  --port 18080     指定端口（默认自动选择）
  --db data.db     指定数据库文件（默认当前目录 campus_recycle.db）
  --no-browser     不自动打开浏览器
  --help           查看帮助

四、演示账号
  管理员：admin / admin123
  学生：  linxiaoyu / campus2026
          chenzihao / campus2026
          suwan     / campus2026
          wanghaoran/ campus2026
          zhaomin   / campus2026
          zhouzhou  / campus2026
          lisiyuan  / campus2026

五、数据与备份
  所有数据（含物品照片）保存在 campus_recycle.db 中，退出程序后复制该文件即可备份；
  删除该文件后重新启动会重新生成默认数据与演示数据。

六、完整说明
  部署细节、常见问题与安全说明见 docs/06-部署说明.md。
