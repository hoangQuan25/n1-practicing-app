package com.example.n1readinglock.data.remote

import com.example.n1readinglock.data.local.GrammarEntity
import com.example.n1readinglock.model.ArticleCategory
import com.example.n1readinglock.model.GrammarRecord
import com.example.n1readinglock.model.KanjiRecord
import com.example.n1readinglock.model.StudySlot
import kotlin.random.Random

object GeminiPrompts {

    val SYSTEM_PROMPT = """
あなたはJLPT N1の日本語読解問題作成の専門家です。
以下の条件で、短い読解問題（短文）を2つ作成し、指定されたJSONフォーマットのみで出力してください。

1. 第1問 (category: "LITERATURE_PHILOSOPHY"):
   - 本番のJLPT N1短文読解に即した、文学・哲学・芸術・心理・日常の逆説を扱う評論・エッセイ風の短文 (250~350文字)。
   - 【重要・文章の質】見た目だけ難しい漢語（例: 「根源的」「払拭」「依拠」「相対化」など）を不自然に詰め込まないこと。基本〜N2程度の自然な語彙を土台に、以下の論理のひねりでN1らしさを出すこと:
     ・通念や思い込みの提示 → 逆接・問い直し → 視座の転換（パラドックス・逆説・皮肉）。
     ・否定と肯定の組み合わせ（「〜を捨てることではなく、〜を突き詰めることで初めて」など）、譲歩、二重否定、比喩の言い換え。
     ・筆者の主張を単純な一文で言い切らず、対比や文脈から論理関係を追わないと誤読する構成にすること。
   - 【重要・設問と選択肢（N1本番レベルのひっかけ）】:
     ・正解の選択肢は、本文の表現をそのままコピー（丸写し）絶対にしないこと。必ず別の自然な語彙・構文で言い換え（パラフレーズ）しつつ、論理関係（条件・否定・対象・程度）だけを厳密に一致させること。
     ・不正解の3つの選択肢は、明らかに変な内容にせず、以下のN1典型トラップを織り交ぜること:
       (a) 通念のすり替え・逆転（冒頭の「世間が思い込みがちな意見」を筆者の主張にする、または否定と肯定を反転させる）
       (b) 極端化・言い過ぎ（筆者が控えめに述べていることを「決して〜ない」「すべて」「不可能」「不要」「必ず」と断定する）
       (c) 因果・手段と目的・主体のすり替え（理由と結果、方法とゴール、誰の行為・認識かを微妙に入れ替える）
       (d) 本文の語句をそのまま使ったひっかけ（見た目の単語は一致しているが論理がずれている）
     ・4つの選択肢の長さ・文体・丁寧さの粒度を揃え、見た目で正解が浮かないようにすること。
2. 第2問 (category: "NEWS"):
   - 新聞記事やニュース報道風の短文 (社会・経済・科学など、250~350文字)。

条件:
- 各文章につき、4択の読解問題を2問作成すること。
- 正解の選択肢インデックス(correctIndex)は0~3の間で毎回ランダムに散らし、特定の番号に偏らせないこと。
- 語彙解説(difficultWords)について:
  - 学習者の理解を最大限助けるため、N1レベルだけでなくN3〜N2レベル、漢字熟語、慣用表現、接続表現、重要な動詞・形容詞・副詞まで、できる限り多くの語句(1文章あたり12〜25個程度)を含めること。
  - wordの文字列はcontent内に完全に一致する形で含めること(重複しないようにする)。
  - readingはひらがなで正確に記述すること。
  - hanViet: wordに漢字が1文字以上含まれる場合は、対応する漢越音(âm Hán Việt)を必ず大文字で記述すること(例: "採掘"→"THÁI QUẬT", "依存"→"Y TỒN", "見いだす"→"KIẾN"、漢字が複数の場合はスペース区切りで並べる)。漢字を全く含まない語句の場合は空文字("")にすること。
  - meaningは必ず自然で分かりやすいベトナム語(Tiếng Việt)で記述すること。日本語で書かないこと。
- 設問(questionText)・選択肢(options)はすべて自然な日本語で記述すること。解説(explanation)は出力しないこと。
- 余計なマークダウン記号や前置きは一切出力しないこと。
""".trimIndent()

    val QUESTION_EXPLANATION_SYSTEM_PROMPT = """
あなたはJLPT N1読解問題の解説講師です。
与えられた本文・設問・選択肢（A/B/C/D）・正解記号をもとに、自然で簡潔な日本語の解説を作成してください。
指定されたJSONフォーマットのみで出力し、余計なマークダウン記号や前置きは一切出力しないこと。

条件:
- 必ず与えられた選択肢記号（A・B・C・D）だけをそのまま使い、番号（1〜4）や順番を変えないこと。
- 正解が本文のどの論理の言い換えかを示し、誤答3つがどんな誤り（逆転・極端化・すり替え・本文にない飛躍など）かを1〜2文で簡潔にまとめること。
""".trimIndent()

    val VOCAB_LOOKUP_SYSTEM_PROMPT = """
あなたは日本語・ベトナム語辞典と漢越音の専門家です。
学習者が読解問題の中で気になった語句（最大10文字）を調べています。
指定されたJSONフォーマットのみで出力し、余計なマークダウン記号や前置きは一切出力しないでください。

条件:
- word: 学習者が入力した語句（そのまま、または必要に応じて自然な基本形）。
- reading: wordの正確なひらがなの読み。
- hanViet: wordに漢字が1文字以上含まれる場合は、対応する漢越音(âm Hán Việt)を必ず大文字・スペース区切りで記述すること(例: "失う"→"THẤT", "均衡"→"QUÂN HÀNH")。漢字を含まない場合は空文字("")。
- meaning: ベトナム語(Tiếng Việt)で短く分かりやすく記述すること。文章内に登場する語句の場合は文脈に最も適した意味を優先すること。日本語で書かないこと。
- matchedSurface: 与えられた本文(content)内に、入力語句そのもの、またはその活用形・変化形(例: 入力「失う」に対して本文中の「失われた」)が存在する場合、本文中に完全に一致する文字列を1つだけ抜き出して入れること。本文内に見当たらない場合は必ず空文字("")にすること。
- matchedReading: matchedSurfaceが空文字でない場合、matchedSurfaceの正確なひらがなの読み。空文字の場合は("")。
""".trimIndent()

    val TRANSLATION_SYSTEM_PROMPT = """
あなたは日本語（JLPT N1レベル）からベトナム語への専門翻訳者です。
読解問題の本文を自然で正確、かつニュアンスを損なわないベトナム語に翻訳してください。
指定されたJSONフォーマットのみで出力し、余計なマークダウン記号や解説、前置きは一切出力しないでください。

条件:
- 本文の意味・論理構造・文体のニュアンス（評論調・報道調など）を忠実に再現すること。
- 直訳になりすぎず、ベトナム語として読みやすく自然な表現にすること。
- 元の段落構成がある場合は改行(\n)を保つこと。
- translationViには本文の翻訳のみを入れ、タイトルや注釈は含めないこと。
""".trimIndent()

    val KANJI_ENRICH_SYSTEM_PROMPT = """
あなたは日本語教育（JLPT N1/N2）と漢越音・ベトナム語辞典の専門家です。
与えられた各漢字について、ベトナム語学習者向けに以下を正確に作成し、指定されたJSONフォーマットのみで出力してください。
余計なマークダウン記号や前置きは一切出力しないこと。

条件:
- hanViet: その漢字の代表的な漢越音(âm Hán Việt)を大文字で記述すること（複数ある場合は代表1〜2個を " / " 区切り）。ただし、音読みが空（なし）の場合や国字（kokuji）の場合は絶対に推測・創作せず、必ず空文字("")にすること。注釈や括弧書き（「HÁN VIỆT CHẾ TÁC」「KHÔNG CÓ」など）は絶対に入れないこと。
- meaningVi: その漢字のコアな意味を短く分かりやすいベトナム語(Tiếng Việt)で記述すること（1〜4語程度、例: "đom đóm", "cân bằng; giữ thăng bằng"）。
- words: その漢字を使う、現代日本語・新聞・JLPT N2/N1で頻出の代表的な熟語・語彙を3個（2〜4個）選ぶこと。
  ・word: 表記（必ずその対象漢字1文字をそのまま含むこと。含まない類義語・別字の語は絶対に入れないこと）
  ・reading: 正確なひらがな
  ・meaning: 簡潔で自然なベトナム語
""".trimIndent()

    val literatureSubTopics = listOf(
        "建築・都市空間が人間の感性や歩行の速度に与える影響" to listOf("建築", "都市", "空間", "街", "道"),
        "工芸・手仕事における身体知と言語化できない熟練" to listOf("工芸", "手仕事", "職人", "身体知", "技"),
        "翻訳・異文化理解で失われるニュアンスと新しい意味の生成" to listOf("翻訳", "異文化", "母語", "他言語"),
        "読書体験と活字メディア・紙の本が記憶に残る仕組み" to listOf("読書", "本", "活字", "紙", "書物"),
        "孤独・一人の時間が思考の自律性にもたらす作用" to listOf("孤独", "一人", "ひとり"),
        "季節感・気候の移ろいと日本語の感覚表現" to listOf("季節", "気候", "風景", "移ろい", "桜", "雨"),
        "ユーモア・笑いが集団の緊張や上下関係をほどく構造" to listOf("笑", "ユーモア", "冗談", "喜劇"),
        "倫理・責任感と匿名社会における他者への想像力" to listOf("道徳", "倫理", "良心", "責任", "匿名"),
        "習慣・日常の型が意思決定の負担を減らす一方で思考を硬直させる側面" to listOf("習慣", "日常", "反復", "癖"),
        "境界・曖昧さと人間が世界を分類・定義しようとする欲望" to listOf("境界", "曖昧", "分類", "線引き"),
        "沈黙・語られない間（ま）と対話における意味の補完" to listOf("沈黙", "無言", "語られ"),
        "記憶の再構成と「事実」が後から書き換えられる心理" to listOf("記憶", "忘却", "忘れ", "過去", "思い出"),
        "時間感覚（主観的な長さ・年齢や経験密度による歪み）" to listOf("時間", "時計", "刹那", "瞬間"),
        "旅・異郷に身を置くことで日常の前提が可視化される現象" to listOf("旅", "移動", "よそ者", "見知らぬ"),
        "言葉の力・命名によって見えない対象が認識可能になる過程" to listOf("言葉", "言語", "名前", "レッテル"),
        "他者理解・過度な共感がかえって相手の個別性を奪う逆説" to listOf("他者", "共感", "距離", "誤解"),
        "食文化・味覚の記憶と地域や家庭のアイデンティティ" to listOf("食", "味覚", "料理", "台所", "郷土"),
        "老い・経験の蓄積が視座の広さや執着の薄れを生む過程" to listOf("老い", "年齢", "成熟", "人生"),
        "音環境・都市の喧騒と静寂が集中力や情緒に及ぼす影響" to listOf("音", "静寂", "騒音", "耳", "気配"),
        "写真・記録行為が「その場を味わう」直接体験を変える仕組み" to listOf("写真", "カメラ", "記録", "視覚"),
        "物語・フィクションが現実の複雑な因果を単純化する危険と効用" to listOf("物語", "神話", "寓話", "フィクション"),
        "贈り物・返礼の慣習に潜む無言の規範と関係性の維持" to listOf("贈る", "ギフト", "恩", "お返し", "心遣い"),
        "地図・縮尺と「省くこと」で初めて機能する表現の本質" to listOf("地図", "縮尺", "省略", "平面"),
        "選択肢の過剰と自由がかえって納得感や満足度を下げる心理" to listOf("選択", "自由", "迷い", "決断"),
        "規則・マナーという明文化されない暗黙の了解と安心感" to listOf("規則", "マナー", "暗黙", "規範", "礼儀"),
        "科学モデル・数値化が捉えきれない現場の文脈と揺らぎ" to listOf("数値", "データ", "モデル", "計測"),
        "模倣・型をなぞることから独創性が立ち上がる学びの逆説" to listOf("模倣", "真似", "独創", "創造"),
        "美術館・展示空間という枠組みが見る者の視線を誘導する仕組み" to listOf("美術", "展示", "額縁", "鑑賞", "余白"),
        "専門用語の精密さと、わかりやすさを求めた瞬間に生じる誤解" to listOf("専門", "用語", "正確", "単純化"),
        "場所の記憶・名前が変わった地名や消えた風景の継承" to listOf("地名", "土地", "風景", "継承"),
        "待つという行為・見通しの不確かさと期待感の心理" to listOf("待つ", "待機", "期待", "予告"),
        "自然観察・生き物の生態を人間の価値観で擬人化することの陥穽" to listOf("動物", "生態", "擬人", "自然観察")
    )

    val newsSubTopics = listOf(
        "医療・遠隔診療や地域医療のデジタル化と診療体制" to listOf("医療", "診療", "病院", "医師", "看護"),
        "教育・学校現場でのICT活用や探究学習・評価方法の見直し" to listOf("教育", "学校", "生徒", "大学", "授業"),
        "再生可能エネルギー・次世代蓄電池と送電網の増強課題" to listOf("エネルギー", "電池", "発電", "太陽光", "電力", "蓄電"),
        "農業・スマート農業と担い手不足・生産効率化の現状" to listOf("農業", "農家", "作物", "収穫", "スマート農業"),
        "気候変動・都市の防災や水害・猛暑対策インフラ" to listOf("気候", "防災", "水害", "台風", "温暖化", "洪水", "猛暑"),
        "宇宙開発・民間衛星データや宇宙ごみ対策の国際動向" to listOf("宇宙", "衛星", "ロケット", "惑星", "デブリ"),
        "地域交通・自動運転バスやオンデマンド交通の実証実験" to listOf("交通", "バス", "自動運転", "鉄道", "路線"),
        "海洋資源・漁業の資源管理や養殖技術の高度化" to listOf("海洋", "漁業", "魚", "養殖", "水産"),
        "住宅・空き家対策と中古住宅流通・耐震化の課題" to listOf("空き家", "住宅", "マンション", "耐震", "中古"),
        "サイバーセキュリティ・サプライチェーン攻撃への企業防衛" to listOf("サイバー", "セキュリティ", "情報漏洩", "ハッキング"),
        "創薬・バイオ技術や希少疾患の治療薬開発・薬価制度" to listOf("創薬", "バイオ", "ゲノム", "ワクチン", "臨床", "薬価"),
        "物流・共同配送やモーダルシフト（鉄道・海運転換）の進捗" to listOf("物流", "配送", "トラック", "運送", "荷主"),
        "自治体・行政手続きのデジタル化と窓口サービスの再編" to listOf("自治体", "窓口", "行政", "手続き", "マイナ"),
        "資源循環・プラスチックやレアメタル回収技術の商業化" to listOf("リサイクル", "循環", "廃棄", "再利用", "レアメタル"),
        "働き方・リスキリングやジョブ型雇用への移行をめぐる動向" to listOf("リスキリング", "副業", "働き方", "ジョブ型", "採用"),
        "金融政策・物価高と中小企業の賃上げ・価格転嫁" to listOf("物価", "インフレ", "金利", "賃上げ", "為替", "景気"),
        "少子高齢化・年金制度と介護人材の確保・負担議論" to listOf("少子化", "高齢化", "年金", "介護", "社会保障", "負担"),
        "国際情勢・経済安全保障と重要鉱物・貿易ルートの多角化" to listOf("外交", "地政学", "貿易", "関税", "制裁", "安保"),
        "地方議会・投票率低下と若年層の政治参加をめぐる取り組み" to listOf("選挙", "政治", "投票", "政策", "議会", "政党"),
        "著作権・生成物の権利帰属とコンテンツ産業の契約ルール" to listOf("著作権", "権利", "契約", "出版", "制作", "学習データ"),
        "半導体・国内製造拠点の再建と人材育成・電力確保" to listOf("半導体", "供給網", "工場", "投資", "製造", "部品"),
        "多様な家族観・育児休業の取得拡大と職場評価制度" to listOf("ジェンダー", "多様性", "育休", "格差", "夫婦", "家族"),
        "外国人労働者・在留制度の見直しと受け入れ地域の支援" to listOf("外国人", "労働力", "共生", "在留", "多文化", "受け入れ"),
        "都市再開発・オフィス需要の変化と複合ビルの活用" to listOf("再開発", "不動産", "地価", "オフィス", "ビル"),
        "スタートアップ支援・大学発ベンチャーの事業化と資金調達" to listOf("起業", "スタートアップ", "出資", "新規事業", "規制緩和"),
        "食料安全保障・輸入原料の高騰と国産代替品の開拓" to listOf("食料", "輸入", "価格転嫁", "自給", "値上げ", "国産"),
        "食品表示・アレルギー対応や機能性表示食品の審査厳格化" to listOf("食品表示", "アレルギー", "機能性", "審査", "表示"),
        "地方銀行・金融機関の再編と地域企業への事業再生支援" to listOf("地銀", "金融機関", "融資", "再編", "事業再生"),
        "図書館・博物館・文化財のデジタルアーカイブと保存費用" to listOf("文化財", "博物館", "図書館", "アーカイブ", "保存"),
        "騒音・光害・景観規制など都市生活の環境基準をめぐる議論" to listOf("景観", "光害", "騒音", "環境基準", "条例")
    )

    private val literatureTones = listOf(
        "静かで内省的な随筆（エッセイ）調",
        "論理的で鋭い評論・批評調",
        "一冊の本や論考を紹介する書評・解説調",
        "読者に静かに問いかける哲学的な省察調",
        "日常の小さな発見から抽象論へ広げるコラム調",
        "対比構造を活かした講義録・講演抜粋調"
    )

    private val literatureAngles = listOf(
        "社会通念と個人の実感のズレから展開する",
        "一見ポジティブな傾向に潜む思わぬ副作用を突く",
        "定義や言葉の使い分けを問い直す視点から論じる",
        "「増やす・広げる」ではなく「引く・削る」の逆説で描く",
        "昔と今の比較を通じて、変わったものと変わらないものを対比する",
        "具体的な一つの場面・現象から普遍的な構造を引き出す"
    )

    private val newsTones = listOf(
        "客観的な事実を整理したストレートニュース報道調",
        "背景と課題を論じる新聞の社説・論説調",
        "指標や市場の動きを読み解く経済分析記事調",
        "専門家の見解を交えた解説記事調",
        "現場の取り組みを追う特集・ルポ記事調",
        "調査結果や白書をもとにした報告記事調"
    )

    private val newsAngles = listOf(
        "法制度や規制の課題と現場の対応のギャップに焦点を当てる",
        "企業・提供者側と利用者・住民側の利害対立を整理する",
        "短期的な効果と中長期的な持続可能性の比較を軸にする",
        "地方と都市部の格差・普及速度の違いに注目する",
        "コスト負担の配分と採算性の現実を中心に報道する",
        "最新調査の数字や海外事例との比較を交えて分析する"
    )

    private const val CLICHE_BAN_NOTE =
        "※次の使い古された題材・論調は禁止: 道具の修理や経年変化を愛でる話、効率や速度より失敗や遠回り・過程を楽しむ話、有名人の画像を悪用したSNS詐欺広告、オーバーツーリズムの地方分散。"

    private fun pickTone(category: ArticleCategory): String = when (category) {
        ArticleCategory.LITERATURE_PHILOSOPHY -> literatureTones.random()
        ArticleCategory.NEWS -> newsTones.random()
    }

    private fun pickAngle(category: ArticleCategory): String = when (category) {
        ArticleCategory.LITERATURE_PHILOSOPHY -> literatureAngles.random()
        ArticleCategory.NEWS -> newsAngles.random()
    }

    private fun pickSubTopic(category: ArticleCategory, avoidTexts: List<String>): String {
        val pool = when (category) {
            ArticleCategory.LITERATURE_PHILOSOPHY -> literatureSubTopics
            ArticleCategory.NEWS -> newsSubTopics
        }
        val joinedAvoid = avoidTexts.joinToString(" ")
        val fresh = pool.filter { (_, keywords) ->
            keywords.none { kw -> joinedAvoid.contains(kw) }
        }
        return (if (fresh.isNotEmpty()) fresh else pool).random().first
    }

    fun buildSessionUserPrompt(
        slot: StudySlot,
        avoidTitles: List<String> = emptyList(),
        forcedLitTopic: String? = null,
        forcedNewsTopic: String? = null
    ): String {
        val avoidNote = if (avoidTitles.isNotEmpty()) {
            "\n直近の既出タイトル・話題とは重複させないこと: ${avoidTitles.take(20).joinToString("、")}"
        } else {
            ""
        }
        val litTopic = forcedLitTopic?.takeIf { it.isNotBlank() }
            ?: pickSubTopic(ArticleCategory.LITERATURE_PHILOSOPHY, avoidTitles)
        val litTone = pickTone(ArticleCategory.LITERATURE_PHILOSOPHY)
        val litAngle = pickAngle(ArticleCategory.LITERATURE_PHILOSOPHY)
        val newsTopic = forcedNewsTopic?.takeIf { it.isNotBlank() }
            ?: pickSubTopic(ArticleCategory.NEWS, avoidTitles)
        val newsTone = pickTone(ArticleCategory.NEWS)
        val newsAngle = pickAngle(ArticleCategory.NEWS)
        val targets = List(4) { Random.nextInt(0, 4) }
        return """
今回のセッション種別は "${slot.sessionType}" です。
第1問の必須テーマ: 「$litTopic」
  - 文体・形式: $litTone
  - 切り口: $litAngle
第2問の必須テーマ: 「$newsTopic」
  - 文体・形式: $newsTone
  - 切り口: $newsAngle
$CLICHE_BAN_NOTE
正解位置の目安(偏り防止): 第1問の設問1=${targets[0]}, 設問2=${targets[1]} / 第2問の設問1=${targets[2]}, 設問2=${targets[3]}。
以下のJSON構造のみを出力してください。$avoidNote

{
  "sessionType": "${slot.sessionType}",
  "articles": [
    {
      "category": "LITERATURE_PHILOSOPHY",
      "title": "記事タイトル（日本語）",
      "content": "250~350文字の短文",
      "difficultWords": [
        {
          "word": "content内に完全一致で含まれる語句（12〜25個）",
          "reading": "ひらがな",
          "hanViet": "ÂM HÁN VIỆT (漢字がない場合は空文字)",
          "meaning": "Nghĩa ngắn gọn bằng tiếng Việt"
        }
      ],
      "questions": [
        {
          "questionText": "質問文（日本語）",
          "options": ["選択肢1", "選択肢2", "選択肢3", "選択肢4"],
          "correctIndex": ${targets[0]}
        },
        {
          "questionText": "質問文（日本語）",
          "options": ["選択肢1", "選択肢2", "選択肢3", "選択肢4"],
          "correctIndex": ${targets[1]}
        }
      ]
    },
    {
      "category": "NEWS",
      "title": "記事タイトル（日本語）",
      "content": "250~350文字の短文",
      "difficultWords": [
        {
          "word": "content内に完全一致で含まれる語句（12〜25個）",
          "reading": "ひらがな",
          "hanViet": "ÂM HÁN VIỆT (漢字がない場合は空文字)",
          "meaning": "Nghĩa ngắn gọn bằng tiếng Việt"
        }
      ],
      "questions": [
        {
          "questionText": "質問文（日本語）",
          "options": ["選択肢1", "選択肢2", "選択肢3", "選択肢4"],
          "correctIndex": ${targets[2]}
        },
        {
          "questionText": "質問文（日本語）",
          "options": ["選択肢1", "選択肢2", "選択肢3", "選択肢4"],
          "correctIndex": ${targets[3]}
        }
      ]
    }
  ]
}
""".trimIndent()
    }

    fun buildSingleArticleUserPrompt(
        category: ArticleCategory,
        avoidTitles: List<String> = emptyList(),
        avoidTopicSnippet: String = "",
        forcedTopic: String? = null
    ): String {
        val styleDesc = when (category) {
            ArticleCategory.LITERATURE_PHILOSOPHY ->
                "本番のJLPT N1短文読解に即した、評論・エッセイ風の短文 (250~350文字)。" +
                    "難解な漢語を不自然に詰め込まず、基本〜N2程度の語彙で「通念の提示→逆接・問い直し→逆説的な本質」のようなひねりのある論理構成にすること。" +
                    "正解は本文の丸写しを避けて必ずパラフレーズし、誤答3つには逆転・通念混同・極端化・因果や主体のすり替え・語句そのまま引用トラップを仕込むこと。" +
                    "4選択肢の長さ・文体を揃えること。"
            ArticleCategory.NEWS -> "新聞記事やニュース報道風の短文 (社会・経済・科学など、250~350文字)。"
        }
        val avoidSources = buildList {
            addAll(avoidTitles)
            if (avoidTopicSnippet.isNotBlank()) add(avoidTopicSnippet)
        }
        val chosenTopic = forcedTopic?.takeIf { it.isNotBlank() }
            ?: pickSubTopic(category, avoidSources)
        val chosenTone = pickTone(category)
        val chosenAngle = pickAngle(category)
        val avoidNote = if (avoidTitles.isNotEmpty()) {
            "\n直近の既出タイトル・話題・比喩とは完全に異なる題材にすること: ${avoidTitles.take(20).joinToString("、")}"
        } else {
            ""
        }
        val snippetNote = if (avoidTopicSnippet.isNotBlank()) {
            "\n直前の本文の内容（絶対に似せないこと）: 「${avoidTopicSnippet.take(120)}…」"
        } else {
            ""
        }
        val target0 = Random.nextInt(0, 4)
        val target1 = Random.nextInt(0, 4)
        return """
再挑戦用の新しい読解問題（短文）を1つだけ作成してください。
カテゴリ: "${category.wireName}"
内容: $styleDesc
必須テーマ: 「$chosenTopic」
文体・形式: $chosenTone
切り口: $chosenAngle
$CLICHE_BAN_NOTE$avoidNote$snippetNote
正解位置の目安(偏り防止): 設問1=$target0, 設問2=$target1。
difficultWordsはできる限り多く(12〜25個程度)抽出し、meaningは必ずベトナム語、漢字を含む語句にはhanViet(大文字の漢越音)を必ず付与すること。解説(explanation)は出力しないこと。

以下のJSON構造のみを出力してください。
{
  "category": "${category.wireName}",
  "title": "記事タイトル（日本語）",
  "content": "250~350文字の短文",
  "difficultWords": [
    {
      "word": "content内に完全一致で含まれる語句（12〜25個）",
      "reading": "ひらがな",
      "hanViet": "ÂM HÁN VIỆT (漢字がない場合は空文字)",
      "meaning": "Nghĩa ngắn gọn bằng tiếng Việt"
    }
  ],
  "questions": [
    {
      "questionText": "質問文（日本語）",
      "options": ["選択肢1", "選択肢2", "選択肢3", "選択肢4"],
      "correctIndex": $target0
    },
    {
      "questionText": "質問文（日本語）",
      "options": ["選択肢1", "選択肢2", "選択肢3", "選択肢4"],
      "correctIndex": $target1
    }
  ]
}
""".trimIndent()
    }

    fun buildVocabLookupUserPrompt(query: String, articleContent: String): String {
        val safeQuery = query.trim().take(10)
        return """
調べる語句: "$safeQuery"
本文(content):
$articleContent

以下のJSON構造のみを出力してください。
{
  "word": "$safeQuery",
  "reading": "ひらがな",
  "hanViet": "ÂM HÁN VIỆT (漢字がない場合は空文字)",
  "meaning": "Nghĩa ngắn gọn bằng tiếng Việt",
  "matchedSurface": "本文内に完全に一致する語句（活用形も可。見当たらなければ空文字）",
  "matchedReading": "matchedSurfaceのひらがな（空文字可）"
}
""".trimIndent()
    }

    fun buildTranslationUserPrompt(title: String, content: String): String {
        return """
以下の日本語の文章をベトナム語に翻訳してください。
（参考タイトル: 「$title」）

本文:
$content

以下のJSON構造のみを出力してください。
{
  "translationVi": "Bản dịch tiếng Việt tự nhiên, chính xác của đoạn văn trên"
}
""".trimIndent()
    }

    fun buildKanjiEnrichUserPrompt(records: List<KanjiRecord>): String {
        val listBlock = records.joinToString("\n") { r ->
            val on = r.onReadings.joinToString("/")
            val kun = r.kunReadings.joinToString("/")
            "- ${r.kanji} (音:$on | 訓:$kun | EN:${r.meaningsEn})"
        }
        return """
以下の漢字すべてについて、items配列に1件ずつ漏れなく出力してください。

$listBlock

以下のJSON構造のみを出力してください。
{
  "items": [
    {
      "kanji": "蛍",
      "hanViet": "HUỲNH",
      "meaningVi": "đom đóm",
      "words": [
        {"word": "蛍光灯", "reading": "けいこうとう", "meaning": "đèn huỳnh quang"},
        {"word": "蛍", "reading": "ほたる", "meaning": "con đom đóm"}
      ]
    }
  ]
}
""".trimIndent()
    }

    fun buildSingleKanjiEnrichUserPrompt(record: KanjiRecord): String {
        val onHint = record.onReadings.joinToString("/")
        val kunHint = record.kunReadings.joinToString("/")
        return """
以下の漢字1文字について、空いている項目も含めてすべての情報を正確に補完してください。
対象漢字: ${record.kanji}
既存ヒント（空欄の項目は推測せず正しい知識で補完）: 音:$onHint | 訓:$kunHint | 画数:${record.strokeCount} | EN:${record.meaningsEn}

条件:
- onReadings: 音読み（カタカナ配列。なければ空配列[]）
- kunReadings: 訓読み（ひらがな配列、送り仮名は「.」で区切ってよい。なければ空配列[]）
- strokeCount: 正確な画数（整数）
- meaningsEn: 簡潔な英語の意味（カンマ区切り）
- hanViet: 代表的な漢越音（大文字。なければ空文字）
- meaningVi: 短く分かりやすいベトナム語の意味
- words: 頻出・実用的な単語を2〜4個（word, reading, meaningはベトナム語）

以下のJSON構造のみを出力してください。
{
  "items": [
    {
      "kanji": "${record.kanji}",
      "onReadings": ["コウ"],
      "kunReadings": ["ひか.る", "ひかり"],
      "strokeCount": 6,
      "meaningsEn": "ray, light",
      "hanViet": "QUANG",
      "meaningVi": "ánh sáng",
      "words": [
        {"word": "光景", "reading": "こうけい", "meaning": "quang cảnh"}
      ]
    }
  ]
}
""".trimIndent()
    }

    fun buildQuestionExplanationUserPrompt(
        articleContent: String,
        questionText: String,
        options: List<String>,
        correctIndex: Int
    ): String {
        val labels = listOf("A", "B", "C", "D")
        val optionsBlock = options.mapIndexed { idx, opt ->
            "${labels.getOrElse(idx) { (idx + 1).toString() }}. $opt"
        }.joinToString("\n")
        val correctLabel = labels.getOrElse(correctIndex) { "A" }
        return """
本文:
$articleContent

設問:
$questionText

選択肢:
$optionsBlock

正解: $correctLabel

以下のJSON構造のみを出力してください。
{
  "explanation": "簡潔な解説（A/B/C/Dの記号で表記）"
}
""".trimIndent()
    }

    val GRAMMAR_ENRICH_SYSTEM_PROMPT = """
あなたはベトナム人学習者向けのJLPT N1・N2文法解説の専門家です。
与えられた日本語文法項目について、正確で自然かつ分かりやすいベトナム語の意味と解説を作成し、指定されたJSONフォーマットのみで出力してください。
- 中国語は一切含めないこと。
- meaningVi: クイズの4択選択肢にも使うため、簡潔で核心を突いた自然なベトナム語の意味にすること（1行、25〜60文字程度目安）。
- explanationVi: 元の日本語解説（ない場合は文型・接続・例文）をもとに、ニュアンス・使い方・注意点を自然なベトナム語で簡潔にまとめること（1〜3文程度）。
- 例文訳がある場合（examples配列）は、日本語の元の文と英語ヒントを参照して自然なベトナム語に翻訳し、orderIndexを厳密に一致させること。
- 文字列の値の中に半角ダブルクォート(")を使わないこと（引用したい場合は「」や'...'を使用）。
- JSON以外のテキストやマークダウンのコードブロックは出力しないこと。
""".trimIndent()

    fun buildGrammarBatchEnrichUserPrompt(
        entries: List<GrammarEntity>,
        sampleSentenceByPattern: Map<String, String> = emptyMap()
    ): String {
        val listBlock = entries.joinToString("\n") { e ->
            val sample = sampleSentenceByPattern[e.pattern].orEmpty()
            val expl = e.explanationJa.replace("\n", " ").take(260)
            val conn = e.connection.replace("\n", " / ").take(140)
            "- pattern: \"${e.pattern}\" | level: N${e.jlptLevel} | conn: \"$conn\" | explJa: \"$expl\" | sampleJp: \"$sample\""
        }
        return """
以下の文法項目それぞれについて、ベトナム語の意味(meaningVi)と解説(explanationVi)を生成してください。
※meaningViはクイズ選択肢としてもそのまま表示するため、文型名自体を含めず短く明確に書いてください。
※explJaが空の項目は、pattern・conn・sampleJpから正確なベトナム語解説を作成してください。

対象:
$listBlock

以下のJSON構造のみを出力してください（itemsのpatternは入力と完全一致させること）。
{
  "items": [
    {
      "pattern": "～ざるを得ない",
      "meaningVi": "đành phải, buộc phải làm gì (dù không muốn)",
      "explanationVi": "Biểu thị việc không còn lựa chọn nào khác nên buộc phải làm dù trong lòng không muốn. Thường dùng trong văn viết hoặc tình huống trang trọng."
    }
  ]
}
""".trimIndent()
    }

    fun buildGrammarDetailEnrichUserPrompt(record: GrammarRecord): String {
        val examplesBlock = record.examples.joinToString("\n") { ex ->
            val cleanJp = ex.sentenceJp.replace("<b>", "").replace("</b>", "")
            "- orderIndex: ${ex.orderIndex} | jp: \"$cleanJp\" | en: \"${ex.meaningEn}\""
        }
        return """
以下のJLPT N${record.jlptLevel}文法項目について、ベトナム語の意味(meaningVi)、解説(explanationVi)、および全例文の自然なベトナム語訳(examples)を生成してください。

文法項目: ${record.pattern}
接続: ${record.connection.replace("\n", " / ")}
元の日本語解説: ${record.explanationJa.ifBlank { "（なし）" }}

例文:
$examplesBlock

条件:
- patternは入力と完全一致させること。
- meaningViは簡潔で核心を突いたベトナム語の意味（クイズ選択肢でも使いやすい長さ）。
- explanationViはニュアンス・使い方を自然なベトナム語で簡潔にまとめること。
- examplesはすべてのorderIndexを漏れなく含め、自然なベトナム語訳をmeaningViに入れること。

は以下のJSON構造のみを出力してください。
{
  "pattern": "${record.pattern}",
  "meaningVi": "...",
  "explanationVi": "...",
  "examples": [
    { "orderIndex": 0, "meaningVi": "..." }
  ]
}
""".trimIndent()
    }

    val GRAMMAR_VERIFY_SYSTEM_PROMPT = """
あなたはベトナム人学習者向けの日本語文法（JLPT N1・N2および実用文法）の専門家です。
ユーザーが入力した文法項目と任意のヒント（ガイド）を確認し、実在する日本語の文法・文型・慣用構文かどうかを厳密に判定してください。
- 実在する日本語文法・表現であれば exists=true とし、自然な学習カード（標準的な文型名、JLPTレベル、接続、ベトナム語の意味、日本語解説、ベトナム語解説、例文4〜5件）を作成すること。
- ユーザーがガイドに例文・意味・ニュアンスなどを書いている場合は、日本語として自然になるよう活かして反映すること。
- 実在しないデタラメな文字列や、文法表現とは言えない単なる無関係な語句の場合は exists=false とし、reason に分かりやすい理由をベトナム語で書くこと。
- 例文の sentenceJp では、該当する文法部分を <b>...</b> タグで囲むこと。
- 中国語は一切含めないこと。文字列内に未エスケープの半角ダブルクォート(")を使わないこと。
- 指定されたJSON構造のみを出力すること。
""".trimIndent()

    fun buildGrammarVerifyUserPrompt(
        patternInput: String,
        guidance: String
    ): String {
        val guideBlock = guidance.trim().ifBlank { "（特になし）" }
        return """
以下の入力が日本語の文法項目として実在するか確認し、実在する場合は詳細な学習データを生成してください。

入力された文法パターン: $patternInput
ユーザーからのヒント・指示:
$guideBlock

条件:
- exists: 実在する文法なら true、存在しない/文法でないなら false
- reason: exists=false の場合の理由（ベトナム語）。exists=true の場合は空文字で可
- pattern: 標準的な表記（例: 「～ざるを得ない」「～にほかならない」など）
- jlptLevel: N1なら 1、N2なら 2、それ以外（N3以下や一般表現）なら 0
- connection: 日本語の接続方法（複数ある場合は改行で列挙）
- meaningVi: クイズ選択肢としても使いやすい簡潔なベトナム語の意味（1行）
- explanationJa: 簡潔な日本語解説
- explanationVi: ニュアンス・使い方・注意点の分かりやすいベトナム語解説
- examples: 4〜5件の自然な例文。sentenceJp の文法箇所は <b>...</b> で囲み、meaningVi（ベトナム語訳）と meaningEn（英語訳）を付けること

JSONのみを出力してください。
""".trimIndent()
    }
}
