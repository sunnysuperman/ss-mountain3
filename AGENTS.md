## 代码排版
- 类内成员整体顺序（参考 JLS / Code Conventions）静态常量 → 静态变量 → 实例变量 → 静态初始化块 → 实例初始化块 → 构造器 → 方法 → 内部类
  同一类别内，按访问权限排：public → protected → default（包级）→ private
  getter/setter方法排在同级别的访问权限方法的最后面
  例外: 标注了@PostConstruct和@PreDestroy的方法（即使不是public权限）紧跟在构造器后面、其他public方法前面
- 使用format下的eclipse-java-style-buildin.xml、eclipse-json.prefs、eclipse-xml.prefs排版约定进行格式化

## 代码异味
- 所有代码需要走项目内配置的sonar、spotbugs、pmd校验

## 文档/设计约定
- 设计文档写到项目的ai/docs目录下
- 脚本写到项目的scripts目录下
