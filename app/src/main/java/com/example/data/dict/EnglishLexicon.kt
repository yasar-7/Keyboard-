package com.example.data.dict

data class LexiconWord(
  val word: String,
  val weight: Int,
)

object EnglishLexicon {
  val contractionCorrections: Map<String, String> =
    mapOf(
      "im" to "I'm",
      "ive" to "I've",
      "ill" to "I'll",
      "id" to "I'd",
      "dont" to "don't",
      "doesnt" to "doesn't",
      "didnt" to "didn't",
      "cant" to "can't",
      "couldnt" to "couldn't",
      "wont" to "won't",
      "wouldnt" to "wouldn't",
      "shouldnt" to "shouldn't",
      "isnt" to "isn't",
      "arent" to "aren't",
      "wasnt" to "wasn't",
      "werent" to "weren't",
      "havent" to "haven't",
      "hasnt" to "hasn't",
      "thats" to "that's",
      "whats" to "what's",
      "heres" to "here's",
      "theres" to "there's",
      "youre" to "you're",
      "theyre" to "they're",
      "weve" to "we've",
      "youve" to "you've",
      "teh" to "the",
      "adn" to "and",
      "taht" to "that",
      "recieve" to "receive",
      "seperate" to "separate",
      "definately" to "definitely",
      "occured" to "occurred",
      "untill" to "until",
      "tommorow" to "tomorrow",
      "becuase" to "because",
      "wich" to "which",
      "thier" to "their",
      "freind" to "friend",
      "beleive" to "believe",
      "langauge" to "language",
      "keybaord" to "keyboard",
      "mesage" to "message",
      "thanku" to "thank you",
    )

  val bigrams: Map<String, List<String>> =
    mapOf(
      "i" to listOf("am", "will", "have", "think", "need", "know"),
      "i'm" to listOf("good", "going", "ready", "coming", "on", "sorry"),
      "how" to listOf("are", "is", "to", "do", "much", "about"),
      "are" to listOf("you", "we", "they", "going", "sure"),
      "good" to listOf("morning", "night", "luck", "game", "job", "evening"),
      "thank" to listOf("you", "god", "so"),
      "thanks" to listOf("for", "a", "bro", "so"),
      "see" to listOf("you", "ya", "later", "soon"),
      "on" to listOf("my", "the", "time", "it"),
      "my" to listOf("way", "friend", "phone", "name", "home"),
      "what" to listOf("is", "are", "do", "about", "happened"),
      "where" to listOf("are", "is", "did", "can"),
      "when" to listOf("are", "is", "will", "did"),
      "can" to listOf("you", "we", "i", "help"),
      "will" to listOf("be", "you", "call", "send", "come"),
      "let" to listOf("me", "us", "go", "know"),
      "please" to listOf("send", "check", "call", "help", "wait"),
      "sorry" to listOf("for", "bro", "i", "about"),
      "happy" to listOf("birthday", "to", "new", "day"),
      "in" to listOf("the", "a", "my", "time"),
      "to" to listOf("the", "be", "do", "you", "go"),
      "for" to listOf("the", "you", "me", "sure"),
      "no" to listOf("problem", "worries", "way", "idea"),
      "have" to listOf("a", "you", "to", "fun"),
      "gg" to listOf("bro", "team", "well", "wp"),
      "nice" to listOf("shot", "game", "one", "try", "work"),
      "coming" to listOf("now", "soon", "home", "online"),
      "call" to listOf("me", "you", "later", "now"),
      "send" to listOf("me", "it", "the", "link"),
    )

  // Curated weighted core English dictionary (~650 high-frequency words for <1ms lookup & low RAM)
  val words: List<LexiconWord> by lazy {
    val raw =
      """
      the:1000 be:980 to:970 of:960 and:955 a:950 in:940 that:930 have:920 i:915
      it:910 for:905 not:900 on:895 with:890 he:885 as:880 you:878 do:875 at:870
      this:865 but:860 his:855 by:850 from:845 they:840 we:835 say:830 her:825 she:820
      or:815 an:810 will:805 my:800 one:795 all:790 would:785 there:780 their:775 what:770
      so:765 up:760 out:755 if:750 about:745 who:740 get:735 which:730 go:725 me:720
      when:715 make:710 can:705 like:700 time:695 no:690 just:685 him:680 know:675 take:670
      people:665 into:660 year:655 your:650 good:648 some:645 could:640 them:635 see:630 other:625
      than:620 then:615 now:612 look:608 only:605 come:602 its:598 over:595 think:592 also:588
      back:585 after:582 use:578 two:575 how:572 our:568 work:565 first:562 well:560 way:558
      even:555 new:552 want:550 because:548 any:545 these:542 give:540 day:538 most:535 us:532
      is:965 are:945 was:925 were:890 been:860 has:870 had:865 did:850 does:830 am:845
      hello:520 hey:518 hi:515 thanks:512 thank:510 please:508 sorry:505 okay:502 ok:500 yes:498
      yeah:495 sure:492 great:490 nice:488 awesome:485 cool:482 amazing:480 love:478 happy:475 morning:472
      night:470 evening:468 afternoon:465 today:462 tomorrow:460 yesterday:458 soon:455 later:452 right:450 left:448
      here:445 where:442 why:440 very:438 much:435 more:432 really:430 actually:428 maybe:425 probably:422
      home:420 house:418 room:415 school:412 college:410 office:408 class:405 meeting:402 call:400 phone:398
      message:395 text:392 chat:390 send:388 sent:385 wait:382 waiting:380 ready:378 start:375 stop:372
      help:370 need:368 check:365 try:362 play:360 game:358 gaming:355 team:352 win:350 match:348
      friend:345 friends:342 family:340 brother:338 sister:335 mom:332 dad:330 name:328 number:325 address:322
      email:320 password:318 link:315 photo:312 video:310 image:308 file:305 app:302 update:300 download:298
      install:295 open:292 close:290 save:288 delete:285 edit:282 copy:280 paste:278 search:275 find:272
      fast:270 speed:268 smooth:265 clean:262 dark:260 light:258 theme:255 keyboard:252 typing:250 sonic:248
      battery:245 memory:242 performance:240 screen:238 sound:235 music:232 song:230 movie:228 food:225 water:222
      lunch:220 dinner:218 breakfast:215 coffee:212 tea:210 sleep:208 tired:205 busy:202 free:200 done:198
      finish:195 finished:192 working:190 studying:188 reading:185 writing:182 watching:180 listening:178 eating:175 drinking:172
      going:170 coming:168 leaving:165 driving:162 walking:160 running:158 flying:155 travel:152 trip:150 plan:148
      weekend:145 monday:142 tuesday:140 wednesday:138 thursday:136 friday:134 saturday:132 sunday:130 month:128 week:126
      hour:124 minute:122 second:120 always:118 never:116 sometimes:114 often:112 usually:110 already:108 still:106
      again:104 almost:102 enough:100 everything:98 nothing:96 something:94 anything:92 everyone:90 someone:88 anyone:86
      things:84 thing:82 place:80 world:78 life:76 story:74 idea:72 question:70 answer:68 problem:66
      solution:64 reason:62 result:60 change:58 move:56 turn:54 hold:52 bring:50 keep:48 tell:46
      ask:44 speak:42 talk:40 listen:38 hear:36 feel:34 believe:32 remember:30 forget:28 understand:26
      learn:24 teach:22 build:20 create:18 design:16 develop:14 test:12 fix:10 share:98 enjoy:95
      celebrate:92 party:90 birthday:88 congratulations:86 welcome:84 goodbye:82 bye:180 bro:260 dude:190 guys:210
      man:200 girl:170 boy:170 baby:160 sir:185 madam:150 boss:140 coach:120 player:185 squad:175
      rush:165 cover:160 revive:155 loot:150 zone:145 drop:140 clutch:140 headshot:135 sniper:130 lag:160
      ping:155 fps:150 graphics:140 ultra:140 settings:210 mode:195 privacy:180 incognito:175 secure:170 safety:160
      account:155 login:150 profile:145 status:140 online:195 offline:165 network:155 wifi:160 data:155 mobile:150
      charging:145 charger:140 cable:130 speaker:125 headphones:120 camera:140 gallery:130 folder:120 document:115 report:110
      project:140 deadline:120 schedule:115 calendar:110 reminder:105 alarm:100 weather:125 rain:120 sunny:115 hot:130
      cold:130 warm:115 fresh:110 sweet:110 spicy:105 tasty:105 delicious:100 price:120 money:150 cash:120
      pay:130 payment:125 order:135 delivery:130 shop:120 market:115 store:110 buy:140 sell:110 book:130
      ticket:120 train:125 bus:125 car:135 bike:135 road:120 city:130 town:115 village:110 country:110
      health:125 doctor:115 hospital:110 medicine:105 gym:130 workout:120 exercise:115 fitness:110 strong:120 power:130
      energy:125 peace:120 calm:115 focus:125 smile:130 laugh:130 funny:140 joke:125 meme:135 sticker:120
      emoji:120 gif:120 beautiful:145 pretty:120 cute:135 smart:130 brilliant:115 honest:110 kind:115 loyal:105
      respect:130 trust:125 hope:125 wish:135 dream:125 luck:135 success:130 victory:125 champion:115
      because:548 although:90 however:95 therefore:85 meanwhile:80 instead:105 without:150 within:110 between:120 through:160
      around:155 across:110 behind:120 inside:130 outside:130 above:100 below:100 near:125 far:120 close:220
      together:150 alone:130 early:140 late:155 quick:140 quickly:130 slowly:110 carefully:105 easily:115 finally:135
      suddenly:110 completely:105 totally:125 definitely:130 absolutely:120 exactly:130 especially:105 basically:115 honestly:120 seriously:125
      little:180 small:160 big:185 large:140 huge:135 long:175 short:145 high:165 low:155 full:165
      empty:120 true:160 false:120 real:165 fake:120 clear:145 simple:140 hard:165 easy:175 difficult:125
      important:165 special:150 normal:135 different:150 same:170 better:210 best:220 worse:110 worst:115 top:170
      bottom:115 front:125 side:130 center:120 middle:115 edge:110 line:130 point:145 part:150 whole:130
      half:135 double:120 single:125 pair:100 group:140 list:135 note:130 notes:125 card:125 page:125
      """
        .trimIndent()
    raw
      .split(Regex("\\s+"))
      .mapNotNull { token ->
        val parts = token.split(":")
        if (parts.size == 2) {
          LexiconWord(parts[0], parts[1].toIntOrNull() ?: 50)
        } else null
      }
      .sortedByDescending { it.weight }
  }
}
