package com.example.n1readinglock.data

import com.example.n1readinglock.data.local.JsonCodec
import com.example.n1readinglock.model.ArticleCategory
import com.example.n1readinglock.model.DifficultWord
import com.example.n1readinglock.model.QuizQuestion
import com.example.n1readinglock.model.ReadingArticle

object FallbackContentProvider {

    private val literaturePool = listOf(
        ReadingArticle(
            category = ArticleCategory.LITERATURE_PHILOSOPHY,
            title = "沈黙が紡ぐ輪郭",
            content = "私たちはとかく言葉を尽くせば真意が伝わると思い込みがちである。しかし、言語は現実の繊細な揺らぎを切り取り、既存の枠組みに当てはめる作用を持つため、表現した瞬間にこぼれ落ちてしまう余白が生じる。対話において相手の沈黙を単なる気まずさや欠落として捉えるのではなく、まだ名付けられていない思考が発酵している時間として許容するとき、初めて表層的なやり取りを超えた理解が芽生える。真の共感とは、雄弁さによって相手の心を満たすことではなく、語られない領域にそっと寄り添う想像力の働きなのである。",
            difficultWords = listOf(
                DifficultWord("とかく", "とかく", "thường hay, dễ có xu hướng"),
                DifficultWord("尽くせば", "つくせば", "nếu dùng hết, dốc hết", "TẬN"),
                DifficultWord("真意", "しんい", "ý định thực sự, chân ý", "CHÂN Ý"),
                DifficultWord("繊細な", "せんさいな", "tinh tế, mong manh, nhạy cảm", "TIÊM TẾ"),
                DifficultWord("揺らぎ", "ゆらぎ", "sự dao động nhẹ, sự rung động"),
                DifficultWord("既存の枠組み", "きそんのわくぐみ", "khuôn khổ có sẵn", "KÝ TỒN / KHUNG"),
                DifficultWord("作用", "さよう", "tác dụng, ảnh hưởng", "TÁC DỤNG"),
                DifficultWord("余白", "よはく", "khoảng trống, phần chừa lại", "DƯ BẠCH"),
                DifficultWord("沈黙", "ちんもく", "sự im lặng", "TRẦM MẶC"),
                DifficultWord("気まずさ", "きまずさ", "sự ngượng ngùng, khó xử", "KHÍ"),
                DifficultWord("欠落", "けつらく", "sự thiếu hụt, mất mát", "KHUYẾT LẠC"),
                DifficultWord("発酵", "はっこう", "lên men; (ẩn dụ) chín muồi theo thời gian", "PHÁT HIẾU"),
                DifficultWord("許容", "きょよう", "chấp nhận, bao dung", "HỨA DUNG"),
                DifficultWord("表層的", "ひょうそうてき", "hời hợt, bề nổi", "BIỂU TẦNG ĐÍCH"),
                DifficultWord("芽生える", "めばえる", "nảy mầm, hình thành", "NHA SINH"),
                DifficultWord("共感", "きょうかん", "sự đồng cảm", "CỘNG CẢM"),
                DifficultWord("雄弁", "ゆうべん", "hùng biện, ăn nói lưu loát", "HÙNG BIỆN"),
                DifficultWord("領域", "りょういき", "lĩnh vực, vùng, miền", "LÃNH VỰC"),
                DifficultWord("寄り添う", "よりそう", "ở sát bên, đồng hành lặng lẽ", "KÝ")
            ),
            questions = listOf(
                QuizQuestion(
                    questionText = "筆者が「言葉で表現した瞬間に余白が生じる」と述べる理由はどれか。",
                    options = listOf(
                        "言語が現実を既存の枠組みに切り取って当てはめるため",
                        "現代人は語彙力が乏しく、感情を言語化できないため",
                        "相手が話を途中で遮り、最後まで聞かないため",
                        "沈黙の時間が長すぎて記憶が薄れてしまうため"
                    ),
                    correctIndex = 0,
                    explanation = "本文第2文で「言語は現実の繊細な揺らぎを切り取り、既存の枠組みに当てはめる作用を持つため」と理由が明示されています。"
                ),
                QuizQuestion(
                    questionText = "筆者の考える「真の共感」に最も近いものはどれか。",
                    options = listOf(
                        "論理的な説得によって相手の誤解を正すこと",
                        "気まずさを避けるために絶えず話題を提供すること",
                        "言葉にされていない部分に想像力を働かせて寄り添うこと",
                        "相手の経験を自分の過去の記憶と完全に一致させること"
                    ),
                    correctIndex = 2,
                    explanation = "最終文に「語られない領域にそっと寄り添う想像力の働きなのである」と結論づけられています。"
                )
            )
        ),
        ReadingArticle(
            category = ArticleCategory.LITERATURE_PHILOSOPHY,
            title = "忘却という恵み",
            content = "記憶は人間の自己同一性を支える礎であるが、もし過去のすべての出来事が寸分違わず保持され続けたとしたら、心はたちまち情報過多に押し潰されてしまうだろう。ニーチェが指摘したように、忘却は単なる能力の衰えや怠慢ではなく、現在を健やかに生き、新たな一歩を踏み出すための能動的な営みである。不要な傷跡や細部の執着を静かに手放すことで、意識の余白が保たれ、私たちは目の前の瞬間に再び瑞々しい驚きを見いだすことができる。覚えること以上に、いかに忘れ去るかが精神のしなやかさを左右する。",
            difficultWords = listOf(
                DifficultWord("自己同一性", "じこどういつせい", "bản sắc cá nhân, ý thức mình vẫn là chính mình", "TỰ KỶ ĐỒNG NHẤT TÍNH"),
                DifficultWord("礎", "いしずえ", "nền tảng, viên đá móng", "SỞ"),
                DifficultWord("寸分違わず", "すんぶんたがわず", "không sai lệch chút nào, y hệt", "THỐN PHÂN VI"),
                DifficultWord("保持", "ほじ", "duy trì, lưu giữ", "BẢO TRÌ"),
                DifficultWord("情報過多", "じょうほうかた", "quá tải thông tin", "TÌNH BÁO QUÁ ĐA"),
                DifficultWord("押し潰され", "おしつぶされ", "bị đè bẹp, nghiền nát", "ÁP HỘI"),
                DifficultWord("忘却", "ぼうきゃく", "sự lãng quên", "VONG KHƯỚC"),
                DifficultWord("衰え", "おとろえ", "sự suy yếu, suy giảm", "SUY"),
                DifficultWord("怠慢", "たいまん", "sự lười biếng, cẩu thả", "ĐÃI MẠN"),
                DifficultWord("健やかに", "すこやかに", "khỏe mạnh, lành mạnh", "KIỆN"),
                DifficultWord("能動的", "のうどうてき", "chủ động, tích cực", "NĂNG ĐỘNG ĐÍCH"),
                DifficultWord("営み", "いとなみ", "hoạt động, sinh hoạt, sự vận hành", "DOANH"),
                DifficultWord("傷跡", "きずあと", "vết sẹo, vết thương cũ", "THƯƠNG TÍCH"),
                DifficultWord("執着", "しゅうちゃく", "sự chấp niệm, bám víu", "CHẤP TRƯỚC"),
                DifficultWord("手放す", "てばなす", "buông bỏ, rời tay", "THỦ PHÓNG"),
                DifficultWord("瑞々しい", "みずみずしい", "tươi mới, tràn đầy sức sống", "THỤY"),
                DifficultWord("見いだす", "みいだす", "tìm thấy, khám phá ra", "KIẾN"),
                DifficultWord("左右する", "さゆうする", "chi phối, quyết định", "TẢ HỮU")
            ),
            questions = listOf(
                QuizQuestion(
                    questionText = "本文における「忘却」の位置づけとして正しいものはどれか。",
                    options = listOf(
                        "記憶力の低下に伴って避けられない不幸な現象",
                        "現在を生き、未来へ進むための積極的な心の働き",
                        "過去の過ちから責任を逃れるための怠慢な態度",
                        "自己同一性を強化する唯一の学習方法"
                    ),
                    correctIndex = 1,
                    explanation = "「単なる能力の衰えや怠慢ではなく、現在を健やかに生き…ための能動的な営みである」と述べられています。"
                ),
                QuizQuestion(
                    questionText = "意識の余白が保たれることによって得られるものは何か。",
                    options = listOf(
                        "すべての過去を正確に思い出す能力",
                        "他人の感情を完全に制御する力",
                        "目の前の瞬間に新鮮な驚きを感じ取る力",
                        "傷つくことのない強固な無関心"
                    ),
                    correctIndex = 2,
                    explanation = "「意識の余白が保たれ、私たちは目の前の瞬間に再び瑞々しい驚きを見いだすことができる」と記されています。"
                )
            )
        ),
        ReadingArticle(
            category = ArticleCategory.LITERATURE_PHILOSOPHY,
            title = "境界の曖昧さ",
            content = "近代社会は物事を明確なカテゴリーに分類し、境界線を引くことで効率性を高めてきた。しかし、自然界や人間の内面は本来、連続的でグラデーションを帯びている。夕暮れ時に昼と夜の境目を探しても決して見つけられないように、喜びと悲しみ、他者と自己の間にも鮮明な断絶は存在しない。境界の曖昧さに耐えられず白黒をつけようとする態度は、一時的な安心感をもたらす反面、世界が本来備えている豊饒な陰影を削ぎ落としてしまう危うさを孕んでいるのである。",
            difficultWords = listOf(
                DifficultWord("近代社会", "きんだいしゃかい", "xã hội cận đại / hiện đại", "CẬN ĐẠI XÃ HỘI"),
                DifficultWord("明確", "めいかく", "rõ ràng, minh xác", "MINH XÁC"),
                DifficultWord("分類", "ぶんるい", "phân loại", "PHÂN LOẠI"),
                DifficultWord("境界線", "きょうかいせん", "đường ranh giới", "CẢNH GIỚI TUYẾN"),
                DifficultWord("効率性", "こうりつせい", "tính hiệu suất", "HIỆU SUẤT TÍNH"),
                DifficultWord("内面", "ないめん", "nội tâm, bên trong", "NỘI DIỆN"),
                DifficultWord("連続的", "れんぞくてき", "mang tính liên tục", "LIÊN TỤC ĐÍCH"),
                DifficultWord("帯びて", "おびて", "mang sắc thái, có tính chất", "ĐỚI"),
                DifficultWord("夕暮れ時", "ゆうぐれどき", "lúc hoàng hôn, chiều tà", "TỊCH MỘ THÌ"),
                DifficultWord("鮮明", "せんめい", "rõ nét, sắc nét", "TIÊN MINH"),
                DifficultWord("断絶", "だんぜつ", "sự đứt gãy, chia cắt hoàn toàn", "ĐOẠN TUYỆT"),
                DifficultWord("曖昧さ", "あいまいさ", "sự mơ hồ, mập mờ", "ÁI MUỘI"),
                DifficultWord("白黒をつけよう", "しろくろをつけよう", "cố phân định trắng đen rạch ròi", "BẠCH HẮC"),
                DifficultWord("反面", "はんめん", "mặt khác, ngược lại", "PHẢN DIỆN"),
                DifficultWord("豊饒", "ほうじょう", "phong phú, trù phú, dồi dào", "PHONG NHIÊU"),
                DifficultWord("陰影", "いんえい", "bóng tối và ánh sáng; chiều sâu sắc thái", "ÂM ẢNH"),
                DifficultWord("削ぎ落として", "そぎおとして", "cắt bỏ, gọt bỏ bớt", "TƯỚC LẠC"),
                DifficultWord("危うさ", "あやうさ", "sự nguy hiểm, rủi ro tiềm ẩn", "NGUY"),
                DifficultWord("孕んで", "はらんで", "tiềm ẩn, chứa đựng bên trong", "DỰNG")
            ),
            questions = listOf(
                QuizQuestion(
                    questionText = "筆者が「夕暮れ時」を例に挙げている意図は何か。",
                    options = listOf(
                        "自然の風景が近代社会より美しいことを強調するため",
                        "対立するように見える概念の間にも明確な境目がないことを示すため",
                        "一日の時間の区切りを正確に管理する重要性を訴えるため",
                        "人間の視覚が時間帯によって不正確になることを説明するため"
                    ),
                    correctIndex = 1,
                    explanation = "昼と夜の境目を見つけられないことになぞらえて、喜びと悲しみなどの間にも鮮明な断絶はないと説明しています。"
                ),
                QuizQuestion(
                    questionText = "白黒をつけようとする態度の問題点はどれか。",
                    options = listOf(
                        "物事の効率性が著しく低下すること",
                        "一時的な安心感さえ得られないこと",
                        "世界の持つ豊かな奥行きを失わせる危険があること",
                        "他者との議論が永久に終わらなくなること"
                    ),
                    correctIndex = 2,
                    explanation = "最終文で「世界が本来備えている豊饒な陰影を削ぎ落としてしまう危うさを孕んでいる」と述べています。"
                )
            )
        )
    )

    private val newsPool = listOf(
        ReadingArticle(
            category = ArticleCategory.NEWS,
            title = "自治体で進むAI窓口の導入と課題",
            content = "全国の自治体で、住民票の発行手続きや福祉制度の案内に対話型AIを活用する動きが急拡大している。深刻化する人手不足を補い、多言語対応の強化にも寄与するとして期待が集まる一方、誤情報の提示による住民の不利益や、個人情報保護の徹底が喫緊の課題となっている。総務省は年度内にも導入ガイドラインを改定し、AIの回答に対して職員が最終確認を行う体制の義務化や、利用履歴の監査基準を明確にする方針だ。専門家は「利便性向上と説明責任の両立が定着の鍵を握る」と指摘している。",
            difficultWords = listOf(
                DifficultWord("自治体", "じちたい", "chính quyền địa phương", "TỰ TRỊ THỂ"),
                DifficultWord("住民票", "じゅうみんひょう", "giấy chứng nhận cư trú / hộ khẩu", "TRÚ DÂN PHIẾU"),
                DifficultWord("福祉制度", "ふくしせいど", "chế độ phúc lợi", "PHÚC CHỈ CHẾ ĐỘ"),
                DifficultWord("対話型", "たいわがた", "dạng hội thoại / tương tác", "ĐỐI THOẠI HÌNH"),
                DifficultWord("活用", "かつよう", "tận dụng, vận dụng hiệu quả", "HOẠT DỤNG"),
                DifficultWord("深刻化", "しんこくか", "trở nên nghiêm trọng", "THÂM KHẮC HÓA"),
                DifficultWord("人手不足", "ひとでぶそく", "thiếu hụt nhân lực", "NHÂN THỦ BẤT TÚC"),
                DifficultWord("補い", "おぎない", "bù đắp, bổ sung", "BỔ"),
                DifficultWord("寄与", "きよ", "đóng góp, góp phần", "KÝ DỰ"),
                DifficultWord("誤情報", "ごじょうほう", "thông tin sai lệch", "NGỘ TÌNH BÁO"),
                DifficultWord("不利益", "ふりえき", "sự bất lợi, thiệt hại", "BẤT LỢI ÍCH"),
                DifficultWord("徹底", "てってい", "triệt để, thực hiện nghiêm ngặt", "TRIỆT ĐỂ"),
                DifficultWord("喫緊", "きっきん", "cấp bách, khẩn thiết", "KHIẾT KHẨN"),
                DifficultWord("総務省", "そうむしょう", "Bộ Nội vụ và Truyền thông (Nhật)", "TỔNG VỤ TỈNH"),
                DifficultWord("改定", "かいてい", "sửa đổi, cập nhật (quy định)", "CẢI ĐỊNH"),
                DifficultWord("義務化", "ぎむか", "bắt buộc hóa", "NGHĨA VỤ HÓA"),
                DifficultWord("監査", "かんさ", "kiểm toán, giám sát kiểm tra", "GIÁM TRA"),
                DifficultWord("利便性", "りべんせい", "tính tiện lợi", "LỢI TIỆN TÍNH"),
                DifficultWord("説明責任", "せつめいせきにん", "trách nhiệm giải trình", "THUYẾT MINH TRÁCH NHIỆM"),
                DifficultWord("両立", "りょうりつ", "cân bằng song song hai yếu tố", "LƯỠNG LẬP")
            ),
            questions = listOf(
                QuizQuestion(
                    questionText = "総務省がガイドライン改定で明確にする方針に含まれているものはどれか。",
                    options = listOf(
                        "窓口職員をすべてAIに置き換える計画",
                        "多言語対応を廃止して日本語のみに限定する基準",
                        "AIの回答に対する職員の最終確認体制の義務化",
                        "住民の個人情報を外部企業へ無償提供する手順"
                    ),
                    correctIndex = 2,
                    explanation = "本文に「AIの回答に対して職員が最終確認を行う体制の義務化や、利用履歴の監査基準を明確にする方針だ」とあります。"
                ),
                QuizQuestion(
                    questionText = "自治体でのAI導入が定着するための条件として専門家が挙げていることは何か。",
                    options = listOf(
                        "運用コストを現在の半分以下に削減すること",
                        "利便性の向上と説明責任を両立させること",
                        "AIの利用を若年層のみに制限すること",
                        "全国の自治体で同一の民間ベンダーを使うこと"
                    ),
                    correctIndex = 1,
                    explanation = "最終文で「利便性向上と説明責任の両立が定着の鍵を握る」と指摘されています。"
                )
            )
        ),
        ReadingArticle(
            category = ArticleCategory.NEWS,
            title = "次世代蓄電池の実用化に向けた産学連携",
            content = "再生可能エネルギーの導入拡大に伴い、天候による発電量の変動を吸収する大型蓄電池の需要が世界的に高まっている。国内の有力大学と電池メーカー数社は20日、希少金属に依存せず低コストで製造できる次世代蓄電池の共同開発プロジェクトを立ち上げたと発表した。従来のリチウムイオン電池と比べて発火リスクが低く、充放電を1万回以上繰り返しても劣化が抑えられる点が特長だ。資源調達における地政学的リスクの軽減にもつながるとして、3年以内の実証実験開始を目指している。",
            difficultWords = listOf(
                DifficultWord("再生可能エネルギー", "さいせいかのうえねるぎー", "năng lượng tái tạo", "TÁI SINH KHẢ NĂNG"),
                DifficultWord("導入拡大", "どうにゅうかくだい", "mở rộng việc áp dụng / đưa vào sử dụng", "ĐẠO NHẬP KHUẾCH ĐẠI"),
                DifficultWord("変動", "へんどう", "sự biến động, thay đổi", "BIẾN ĐỘNG"),
                DifficultWord("吸収", "きゅうしゅう", "hấp thụ, bù đắp dao động", "HẤP THU"),
                DifficultWord("蓄電池", "ちくでんち", "pin lưu trữ điện, ắc quy", "SÚC ĐIỆN TRÌ"),
                DifficultWord("需要", "じゅよう", "nhu cầu (thị trường)", "NHU YẾU"),
                DifficultWord("希少金属", "きしょうきんぞく", "kim loại hiếm (rare metal)", "HY THIỂU KIM THUỘC"),
                DifficultWord("依存", "いぞん", "phụ thuộc vào", "Y TỒN"),
                DifficultWord("次世代", "じせだい", "thế hệ tiếp theo", "THỨ THẾ ĐẠI"),
                DifficultWord("発火リスク", "はっかりすく", "rủi ro cháy nổ / bốc cháy", "PHÁT HỎA"),
                DifficultWord("充放電", "じゅうほうでん", "sạc và xả điện", "SUNG PHÓNG ĐIỆN"),
                DifficultWord("劣化", "れっか", "sự suy giảm chất lượng, lão hóa", "LIỆT HÓA"),
                DifficultWord("調達", "ちょうたつ", "mua sắm, cung ứng, huy động", "ĐIỀU ĐẠT"),
                DifficultWord("地政学的", "ちせいがくてき", "mang tính địa chính trị", "ĐỊA CHÍNH HỌC ĐÍCH"),
                DifficultWord("軽減", "けいげん", "giảm nhẹ, giảm bớt", "KHINH GIẢM"),
                DifficultWord("実証実験", "じっしょうじっけん", "thử nghiệm thực chứng / thực tế", "THỰC CHỨNG THỰC NGHIỆM")
            ),
            questions = listOf(
                QuizQuestion(
                    questionText = "今回発表された次世代蓄電池の特長として記事に挙げられているものはどれか。",
                    options = listOf(
                        "希少金属を大量に使用することで充電時間を短縮した点",
                        "従来の電池より発火リスクが低く、繰り返し使用による劣化が少ない点",
                        "天候の変動に関係なく電池そのものが発電できる点",
                        "すでに国内外の一般家庭へ広く普及している点"
                    ),
                    correctIndex = 1,
                    explanation = "本文に「発火リスクが低く、充放電を1万回以上繰り返しても劣化が抑えられる点が特長だ」と記載されています。"
                ),
                QuizQuestion(
                    questionText = "このプロジェクトが資源調達面でもたらす期待効果は何か。",
                    options = listOf(
                        "海外からの電力輸入量を倍増できること",
                        "地政学的リスクの軽減につながること",
                        "すべての火力発電所を今年中に廃止できること",
                        "リチウムの価格を即座に引き上げること"
                    ),
                    correctIndex = 1,
                    explanation = "最終文に「資源調達における地政学的リスクの軽減にもつながるとして」と明記されています。"
                )
            )
        ),
        ReadingArticle(
            category = ArticleCategory.NEWS,
            title = "物流の2024年問題以降、共同配送が加速",
            content = "トラック運転手の時間外労働規制が強化されたことを受け、競合する食品メーカーや小売企業が垣根を越えて「共同配送」に踏み切る事例が相次いでいる。積載率の低いトラックを別々に走らせる従来の非効率な商習慣を改め、輸送ルートを統合することで、運転手の拘束時間短縮と二酸化炭素排出量の削減を同時に図る狙いだ。一方、荷主ごとに異なる納品基準や梱包仕様の統一には調整が難航するケースも少なくなく、業界全体のデジタル連携基盤の整備が急務とされている。",
            difficultWords = listOf(
                DifficultWord("物流", "ぶつりゅう", "logistics, vận chuyển lưu thông hàng hóa", "VẬT LƯU"),
                DifficultWord("時間外労働", "じかんがいろうどう", "làm thêm giờ, tăng ca", "THÌ GIAN NGOẠI LAO ĐỘNG"),
                DifficultWord("規制", "きせい", "quy chế, quy định kiểm soát", "QUY CHẾ"),
                DifficultWord("競合", "きょうごう", "cạnh tranh", "CẠNH HỢP"),
                DifficultWord("小売企業", "こうりきぎょう", "doanh nghiệp bán lẻ", "TIỂU MẠI XÍ NGHIỆP"),
                DifficultWord("垣根を越えて", "かきねをこえて", "vượt qua rào cản (giữa các bên)", "VIÊN / VIỆT"),
                DifficultWord("踏み切る", "ふみきる", "mạnh dạn quyết định thực hiện", "ĐẠP THIẾT"),
                DifficultWord("相次いで", "あいついで", "liên tiếp xảy ra", "TƯƠNG THỨ"),
                DifficultWord("積載率", "せきさいりつ", "tỷ lệ lấp đầy tải trọng xe", "TÍCH TẢI SUẤT"),
                DifficultWord("非効率", "ひこうりつ", "kém hiệu quả", "PHI HIỆU SUẤT"),
                DifficultWord("商習慣", "しょうしゅうかん", "tập quán thương mại", "THƯƠNG TẬP QUÁN"),
                DifficultWord("統合", "とうごう", "tích hợp, hợp nhất", "THỐNG HỢP"),
                DifficultWord("拘束時間", "こうそくじかん", "tổng thời gian bị ràng buộc công việc", "CÂU THÚC THÌ GIAN"),
                DifficultWord("排出量", "はいしゅつりょう", "lượng phát thải", "BÀI XUẤT LƯỢNG"),
                DifficultWord("削減", "さくげん", "cắt giảm", "TƯỚC GIẢM"),
                DifficultWord("荷主", "にぬし", "chủ hàng", "HÀ CHỦ"),
                DifficultWord("納品基準", "のうひんきじゅん", "tiêu chuẩn giao hàng", "NẠP PHẨM KÝ CHUẨN"),
                DifficultWord("梱包仕様", "こんぽうしよう", "quy cách đóng gói", "KHỔN BAO SĨ DẠNG"),
                DifficultWord("難航", "なんこう", "gặp khó khăn, bế tắc (đàm phán)", "NAN HÀNG"),
                DifficultWord("急務", "きゅうむ", "nhiệm vụ cấp bách", "CẤP VỤ")
            ),
            questions = listOf(
                QuizQuestion(
                    questionText = "記事にある「共同配送」の主な目的の組み合わせとして正しいものはどれか。",
                    options = listOf(
                        "運転手の拘束時間短縮と二酸化炭素排出量の削減",
                        "商品価格の引き上げと店舗数の縮小",
                        "輸送ルートの細分化と個別納品の徹底",
                        "競合他社の市場からの排除と独占の強化"
                    ),
                    correctIndex = 0,
                    explanation = "本文第2文に「運転手の拘束時間短縮と二酸化炭素排出量の削減を同時に図る狙いだ」と述べられています。"
                ),
                QuizQuestion(
                    questionText = "共同配送を広げるうえで現在課題となっていることは何か。",
                    options = listOf(
                        "トラックの運転手希望者が過剰になっていること",
                        "荷主ごとに異なる納品基準や梱包仕様の統一調整が難しいこと",
                        "食品の賞味期限が法律で撤廃されたこと",
                        "消費者が店舗での購入を一切やめたこと"
                    ),
                    correctIndex = 1,
                    explanation = "「荷主ごとに異なる納品基準や梱包仕様の統一には調整が難航するケースも少なくなく」と指摘されています。"
                )
            )
        )
    )

    fun pickSessionArticles(avoidTitles: List<String> = emptyList()): List<ReadingArticle> {
        val lit = pickOne(ArticleCategory.LITERATURE_PHILOSOPHY, avoidTitles)
        val news = pickOne(ArticleCategory.NEWS, avoidTitles)
        return listOf(lit, news)
    }

    fun pickOne(category: ArticleCategory, avoidTitles: List<String> = emptyList()): ReadingArticle {
        val pool = when (category) {
            ArticleCategory.LITERATURE_PHILOSOPHY -> literaturePool
            ArticleCategory.NEWS -> newsPool
        }
        val avoidSet = avoidTitles.toSet()
        val candidates = pool.filter { it.title !in avoidSet }
        val chosen = (if (candidates.isNotEmpty()) candidates else pool).random()
        return chosen.copy(
            questions = chosen.questions.map { JsonCodec.shuffleQuestionOptions(it) }
        )
    }
}
