package org.omarchy.music

/** (8.4.4, the owner's) The owner's mood examples that come with the app, for everyone: a copy of
 *  docs/mood-examples.tsv (the same lines; a test checks they match). The app also fetches that file from the
 *  published branch now and then ([MoodExampleRules.LIVE_URL]), so examples added there reach everyone without an update.
 *  Made from the examples the owner sends in (Moods tab › Your mood examples › Copy for Claude). */
object MoodExamplesShipped {
    // (in parts of 80 lines: one long chain of + made the compiler run out of stack)
    val TEXT: String get() = PARTS
    private val PARTS: String by lazy { listOf(p0(), p1(), p2(), p3(), p4(), p5()).joinToString("") }

    private fun p0(): String = "Beautiful Day\tSurfaces\tGroovy\tright\t\t1797292800000\n" +
        "Listerine\tHippo Campus\tGroovy\tright\t\t1797292800000\n" +
        "5\tHOAX\tGroovy\tright\t\t1797292800000\n" +
        "Backdrifts\tRadiohead\tGroovy\twrong\tEnergetic\t1797292800000\n" +
        "All Alone\tfun.\tGroovy\twrong\tEnergetic\t1797292800000\n" +
        "Girl\tJukebox the Ghost\tGroovy\twrong\tEnergetic\t1797292800000\n" +
        "Thunder\tImagine Dragons\tGroovy\twrong\tEnergetic\t1797292800000\n" +
        "Bullet in a Gun\tImagine Dragons\tGroovy\twrong\tEnergetic\t1797292800000\n" +
        "777\tJoji\tGroovy\twrong\tEnergetic\t1797292800000\n" +
        "Afterthought\tJoji\tGroovy\twrong\tCalm\t1797292800000\n" +
        "SAD!\tXXXTENTACION\tSad\tright\t\t1797292800000\n" +
        "Silly Girl\tChloe Moriondo\tSad\tright\t\t1797292800000\n" +
        "Mama's Gun\tGlass Animals\tSad\twrong\tEnergetic\t1797292800000\n" +
        "2Young\tStop Light Observations\tSad\twrong\tEnergetic\t1797292800000\n" +
        "Nitrous\tJoji\tSad\twrong\tEnergetic\t1797292800000\n" +
        "A Thousand Bad Times\tPost Malone\tSad\twrong\tEnergetic\t1797292800000\n" +
        "10 Feet\tJuice WRLD\tSad\twrong\tEnergetic\t1797292800000\n" +
        "Alien Boy\tOliver Tree\tHappy;Energetic\twrong\tHappy;Energetic;Focus\t1797839704047\n" +
        "Ban All the Music 2\tNothing But Thieves\tCalm\tright\t\t1797292800000\n" +
        "Sail to the Moon\tRadiohead\tCalm\tright\t\t1797292800000\n" +
        "Call Me Back\tThe Strokes\tCalm\tright\t\t1797292800000\n" +
        "Right Down the Line\tGerry Rafferty\tCalm\tright\t\t1797292800000\n" +
        "Bleach\tHOAX\tCalm\tright\t\t1797292800000\n" +
        "Call It Fate, Call It Karma\tThe Strokes\tCalm\tright\t\t1797292800000\n" +
        "23\tNoah Kahan\tCalm\tright\t\t1797292800000\n" +
        "Astronaut\tBeach House\tCalm\tright\t\t1797292800000\n" +
        "Back and Forth\tJuice WRLD\tCalm\tright\t\t1797292800000\n" +
        "Blood, Sweat, Tears V2\tJuice WRLD\tCalm\twrong\tEnergetic\t1797292800000\n" +
        "Just Like You\tJarren Benton\tCalm\twrong\tEnergetic\t1797292800000\n" +
        "Blue\tJon Bellion\tCalm\twrong\tGroovy\t1797292800000\n" +
        "Burn\tJuice WRLD\tCalm\twrong\tGroovy\t1797292800000\n" +
        "Beast and the Harlot\tAvenged Sevenfold\tEnergetic\tright\t\t1797292800000\n" +
        "Click Click Boom\tSaliva\tEnergetic\tright\t\t1797292800000\n" +
        "Breaking the Habit\tLinkin Park\tEnergetic\tright\t\t1797292800000\n" +
        "Can't Stop\tRed Hot Chili Peppers\tEnergetic\tright\t\t1797292800000\n" +
        "Money Bag\tJarren Benton\tEnergetic\tright\t\t1797292800000\n" +
        "Wish Me Well\tJuice WRLD\tEnergetic\tright\t\t1797292800000\n" +
        "Borrowed Time\tGuardin\tEnergetic\twrong\tGroovy\t1797292800000\n" +
        "Be Yourself\tAudioslave\tEnergetic\twrong\tGroovy\t1797292800000\n" +
        "Clouds\tImagine Dragons\tBittersweet\tright\t\t1797292800000\n" +
        "Another Round\tK.Flay\tBittersweet\tright\t\t1797292800000\n" +
        "Daisies\tGuardin\tBittersweet\tright\t\t1797292800000\n" +
        "All Alright\tfun.\tBittersweet\tright\t\t1797292800000\n" +
        "First\tmxmtoon\tBittersweet\tright\t\t1797292800000\n" +
        "Backbone\tDroeloe\tBittersweet\tright\t\t1797292800000\n" +
        "Cigarette Daydreams\tCage the Elephant\tBittersweet\tright\t\t1797292800000\n" +
        "Don't Forget Where You Came From\tRen\tBittersweet;Focus\tright\t\t1797292800000\n" +
        "better\tCavetown\tBittersweet\twrong\tSad\t1797292800000\n" +
        "Banana Bread\tCavetown\tBittersweet\twrong\tSad\t1797292800000\n" +
        "Cinematic\tOwl City\tHappy\tright\t\t1797292800000\n" +
        "Cloud Nine\tOwl City\tHappy\tright\t\t1797292800000\n" +
        "Dreams and Disasters\tOwl City\tHappy\tright\t\t1797292800000\n" +
        "Adam, Check Please\tOwl City\tHappy\tright\t\t1797292800000\n" +
        "Dance No More\tHarry Styles\tHappy\tright\t\t1797292800000\n" +
        "Shotgun\tGeorge Ezra\tHappy\twrong\tHappy;Energetic;Focus\t1797839735986\n" +
        "Bubbly\tColbie Caillat\tHappy\tright\t\t1797292800000\n" +
        "Big White Bed\tAJR\tHappy\tright\t\t1797292800000\n" +
        "24/7/365\tSurfaces\tHappy\tright\t\t1797292800000\n" +
        "AA\tJuice WRLD\tHappy\tright\t\t1797292800000\n" +
        "The Lotto\tIngrid Michaelson\tHappy\tright\t\t1797292800000\n" +
        "World Map\tRémi Gazel\tHappy\tright\t\t1797292800000\n" +
        "All 4 Nothing (I'm So In Love)\tLauv\tHappy\twrong\tBittersweet;Romantic\t1797292800000\n" +
        "Anxiety\tJuice WRLD\tHappy\twrong\tBittersweet\t1797292800000\n" +
        "Black & Blue\tMiike Snow\tHappy\twrong\tBittersweet\t1797292800000\n" +
        "Church\tColdplay\tHappy\twrong\tBittersweet\t1797292800000\n" +
        "Fog\tRadiohead\tHappy\twrong\tBittersweet\t1797292800000\n" +
        "Archipelago\tMiike Snow\tHappy\twrong\tBittersweet\t1797292800000\n" +
        "Lazuli\tBeach House\tDreamy\tright\t\t1797292800000\n" +
        "Dreamland\tGlass Animals\tDreamy\tright\t\t1797292800000\n" +
        "Sail to the Moon\tRadiohead\tDreamy\tright\t\t1797292800000\n" +
        "Black Car\tBeach House\tDreamy\tright\t\t1797292800000\n" +
        "30 Lives\tImagine Dragons\tDreamy\twrong\t\t1797292800000\n" +
        "Bandito\ttwenty one pilots\tDreamy\twrong\t\t1797292800000\n" +
        "The Night Will Always Win\tManchester Orchestra\tDreamy\twrong\t\t1797292800000\n" +
        "Judge, Jury and Executioner\tAtoms for Peace\tDreamy\twrong\t\t1797292800000\n" +
        "Believer\tImagine Dragons\tFocus\twrong\tEnergetic;Focus\t1797839957904\n" +
        "Whatever It Takes\tImagine Dragons\tFocus\tright\t\t1797292800000\n" +
        "Collide\tJarren Benton\tFocus\tright\t\t1797292800000\n" +
        "BAM\tJAY-Z\tFocus\tright\t\t1797292800000\n" +
        "I Ain't Worried\tOneRepublic\tFocus\twrong\tHappy;Energetic;Focus\t1797839873866\n"

    private fun p1(): String = "TIME 2\thalf•alive\tFocus\twrong\t\t1797292800000\n" +
        "Plot Twist\tSigrid\tFocus\twrong\t\t1797292800000\n" +
        "Rocks\tImagine Dragons\tFocus\twrong\t\t1797292800000\n" +
        "Two Kinds of Happiness\tThe Strokes\tFocus\twrong\t\t1797292800000\n" +
        "Lost It All\tAvenged Sevenfold\tFocus\twrong\t\t1797292800000\n" +
        "Gods Don't Pray\tImagine Dragons\tFocus\twrong\t\t1797292800000\n" +
        "Beautiful Times (feat Lindsey Stirling)\tOwl City\tFocus;Happy;Energetic;Romantic\twrong\tBittersweet;Energetic;Focus\t1797406976302\n" +
        "Patience\tBad Suns\tFocus;Romantic;Energetic\twrong\tEnergetic;Focus\t1797406976302\n" +
        "Day by Day\tDirty Heads\tFocus;Groovy\twrong\tHappy;Groovy\t1797406976302\n" +
        "Glorious (feat Skylar Grey)\tMacklemore\tFocus;Energetic\twrong\tHappy;Energetic;Focus\t1797406976302\n" +
        "Shadows\tJon Bellion\tFocus;Bittersweet;Romantic;Energetic\twrong\tHappy;Groovy\t1797406976302\n" +
        "100 Shots\tYoung Dolph\tEnergetic;Focus;Happy\twrong\tEnergetic;Focus\t1797406976302\n" +
        "Doubting Me\tJuice WRLD\tFocus;Energetic\twrong\tEnergetic\t1797406976302\n" +
        "Roaring 20s\tPanic! At the Disco\tEnergetic;Focus\twrong\tEnergetic\t1797406976302\n" +
        "Speed Of Light\tImagine Dragons\tFocus;Happy;Groovy\twrong\tHappy;Energetic;Focus\t1797406976302\n" +
        "Lemon to a Knife Fight\tThe Wombats\tFocus;Energetic\twrong\tEnergetic;Romantic\t1797406976302\n" +
        "iAAM\tColdplay\tFocus;Romantic;Groovy\twrong\tHappy;Energetic;Focus\t1797406976302\n" +
        "500 Carats\tJuice WRLD\tEnergetic;Focus\twrong\tEnergetic\t1797406976302\n" +
        "Anything But Normal\tJuice WRLD\tEnergetic;Focus\twrong\tEnergetic;Focus;Romantic\t1797406976302\n" +
        "Number One\tBalu Brigada\tFocus;Romantic;Energetic;Happy\twrong\tHappy;Energetic;Romantic\t1797406976302\n" +
        "All That\tOliver Tree\tFocus;Groovy\twrong\tEnergetic;Focus\t1797406976302\n" +
        "Flood\tHippo Campus\tFocus;Groovy\twrong\tGroovy;Sad\t1797406976302\n" +
        "High Again\tJuice WRLD\tFocus;Groovy\twrong\tEnergetic;Focus\t1797406976302\n" +
        "Ain't Nothing To It\tJuice WRLD\tEnergetic;Focus;Happy\twrong\tEnergetic;Focus\t1797406976302\n" +
        "1993 (feat Little Ricky ZR3)\tOliver Tree\tFocus;Energetic;Happy\twrong\tEnergetic;Focus\t1797406976302\n" +
        "Astray\tJuice WRLD\tEnergetic;Focus\twrong\tEnergetic\t1797406976302\n" +
        "No Jumper\tJuice WRLD\tEnergetic;Focus\twrong\tEnergetic\t1797406976302\n" +
        "San Francisco\tImagine Dragons\tFocus;Energetic\twrong\tEnergetic\t1797406976302\n" +
        "Something to Believe In\tYoung the Giant\tFocus;Energetic;Bittersweet\twrong\tBittersweet;Energetic\t1797406976302\n" +
        "Miracles (Someone Special)\tColdplay\tFocus;Groovy\twrong\tHappy;Energetic;Focus\t1797406976302\n" +
        "63 (with MadeInTYO)\tJuice WRLD\tFocus;Energetic\twrong\tEnergetic\t1797406976302\n" +
        "Winners Never Quit\tOwl City\tFocus;Energetic\twrong\tHappy;Energetic;Focus\t1797406976302\n" +
        "Born\tImagine Dragons\tFocus;Energetic\twrong\tHappy;Energetic;Focus\t1797839987345\n" +
        "A2Z\tBabyTron\tEnergetic;Focus\tright\t\t1797406976295\n" +
        "Carry On\tAvenged Sevenfold\tEnergetic;Focus\tright\t\t1797406976295\n" +
        "Power\tRen\tFocus;Energetic\tright\t\t1797406976295\n" +
        "Whatever It Takes\tImagine Dragons\tEnergetic;Focus\tright\t\t1797406976295\n" +
        "Attachments (with Young Thug)\tJuice WRLD\tEnergetic;Focus\tright\t\t1797406976295\n" +
        "autograph (on my line)\tJuice WRLD\tEnergetic;Focus\tright\t\t1797406976295\n" +
        "Adrenaline Rush\tTwista\tEnergetic;Focus\tright\t\t1797406976295\n" +
        "Grinding All My Life\tNipsey Hussle\tEnergetic;Focus\tright\t\t1797406976295\n" +
        "Astronaut In The Ocean\tMasked Wolf\tEnergetic;Focus\tright\t\t1797406976295\n" +
        "Last Time That I Checc’d (feat YG)\tNipsey Hussle\tEnergetic;Focus\tright\t\t1797406976295\n" +
        "Aspen\tYoung Dolph\tEnergetic;Focus;Happy\tright\t\t1797406976295\n" +
        "Warriors\tImagine Dragons\tFocus;Energetic\tright\t\t1797406976295\n" +
        "92 Explorer\tPost Malone\tFocus;Energetic\tright\t\t1797406976295\n" +
        "ALL IN\tKFlay, 2XT & K.Flay\tEnergetic;Focus\tright\t\t1797406976295\n" +
        "wav bury me alive\tJuice WRLD\tEnergetic;Focus\tright\t\t1797406976295\n" +
        "#1\tImagine Dragons\tFocus;Energetic\tright\t\t1797406976295\n" +
        "The Creator\tImagine Dragons\tEnergetic;Focus\tright\t\t1797406976295\n" +
        "24 Hours\tJuice WRLD\tEnergetic;Focus\tright\t\t1797406976295\n" +
        "100 Bars & Gunnin\tRamirez\tEnergetic;Focus\tright\t\t1797406976295\n" +
        "Not An Option\tJuice WRLD\tEnergetic;Focus\tright\t\t1797406976295\n" +
        "Brave\tSara Bareilles\tFocus;Energetic\twrong\tHappy;Energetic\t1797404677358\n" +
        "Underdog\tImagine Dragons\tFocus;Romantic;Energetic\twrong\tHappy;Energetic\t1797403807927\n" +
        "On Time\tWallows\tSad;Romantic;Groovy\tright\t\t1797795626407\n" +
        "Hold It Down\tNoah Kahan\tSad;Calm\tright\t\t1797795382945\n" +
        "Something, in General\tRitt Momney\tSad;Calm\tright\t\t1797795324726\n" +
        "is your bedroom ceiling bored\tCavetown\tRomantic;Sad;Groovy\tright\t\t1797795078428\n" +
        "better\tCavetown\tSad;Calm\tright\t\t1797795055427\n" +
        "True Love Waits\tRadiohead\tRomantic;Sad;Calm\tright\t\t1797795021455\n" +
        "My Head Is Not My Friend\tThe Wombats\tSad;Calm\tright\t\t1797794891712\n" +
        "Jdnt\tGlass Animals\tDreamy;Sad;Calm\tright\t\t1797794457961\n" +
        "Everlasting Love\tJuice WRLD\tRomantic;Sad;Groovy\tright\t\t1797794374893\n" +
        "Anxious\tHippo Campus\tSad;Groovy\tright\t\t1797794350836\n" +
        "The Way\tJuice WRLD\tSad;Calm\tright\t\t1797794216679\n" +
        "Are You Serious\tKFlay\tSad;Groovy\tright\t\t1797793948920\n" +
        "Burn\tJuice WRLD\tSad;Calm\tright\t\t1797793914020\n" +
        "Excuse Me (II)\tNothing But Thieves\tSad;Calm\tright\t\t1797793883671\n" +
        "Dear\tCavetown\tSad;Calm\tright\t\t1797793839625\n" +
        "Souls\tHippo Campus\tBittersweet;Friendship;Groovy\twrong\tHappy;Groovy;Friendship\t1797792201153\n" +
        "Best Friend\tImagine Dragons\tFriendship;Calm\twrong\tGroovy;Romantic\t1797792001492\n" +
        "At The Risk Of Feeling Dumb\ttwenty one pilots\tFriendship;Bittersweet;Groovy\twrong\tBittersweet;Energetic;Friendship\t1797791845087\n" +
        "Come Hang Out\tAJR\tFriendship;Bittersweet;Energetic\tright\t\t1797791607481\n" +
        "Lemon Boy\tCavetown\tFriendship;Bittersweet;Energetic\twrong\tBittersweet;Groovy;Friendship\t1797791578036\n" +
        "Z Nation\tJuice WRLD\tEnergetic;Focus;Friendship\twrong\tGroovy;Friendship\t1797791530938\n" +
        "Backwards\tForrest\tFriendship;Happy;Groovy\tright\t\t1797791440479\n" +
        "OTT\tBENEE\tBittersweet;Friendship;Energetic\twrong\tBittersweet;Groovy;Friendship\t1797791165627\n" +
        "Hands\tCavetown\tBittersweet;Friendship;Energetic\twrong\tBittersweet;Groovy;Friendship\t1797790888359\n" +
        "MIDDLE CHILD\tJ Cole\tFocus;Energetic;Friendship\tright\t\t1797790844873\n"

    private fun p2(): String = "Compromised (v2)\tJuice WRLD\tFriendship;Calm\twrong\tGroovy;Friendship\t1797790433255\n" +
        "Killing Lies\tThe Strokes\tFriendship;Energetic;Bittersweet\twrong\tBittersweet;Groovy;Friendship\t1797790384063\n" +
        "GOOD TIME\tNiko Moon\tHappy;Friendship;Energetic\twrong\tHappy;Groovy;Friendship\t1797790287169\n" +
        "All My Friends\tOwl City\tHappy;Friendship;Energetic\tright\t\t1797790237152\n" +
        "Bounce Man\ttwenty one pilots\tBittersweet;Calm;Groovy;Friendship\twrong\tBittersweet;Groovy;Friendship\t1797790190138\n" +
        "Take Some Time\tSurfaces\tFriendship;Happy;Energetic\twrong\tHappy;Calm;Romantic\t1797790031471\n" +
        "Old Friends\tColdplay\tFriendship;Bittersweet;Calm\tright\t\t1797789965510\n" +
        "Everything I Need\tQuinn XCII\tFriendship;Calm\twrong\tHappy;Groovy;Friendship\t1797789942437\n" +
        "Relocate\tJuice WRLD\tEnergetic;Focus;Friendship\twrong\tEnergetic;Focus\t1797789793657\n" +
        "Sophie's House\thalf•alive\tBittersweet;Friendship;Groovy\tright\t\t1797789593797\n" +
        "Only Friend\tWallows\tBittersweet;Friendship;Energetic\tright\t\t1797789512114\n" +
        "Punch Bowl\tPusha T\tEnergetic;Friendship\twrong\tEnergetic;Focus;Friendship\t1797789268830\n" +
        "So Glad You Made It (feat Nick Hexum)\tDirty Heads\tHappy;Friendship;Energetic\twrong\tHappy;Groovy;Friendship\t1797789080064\n" +
        "Ginger Lemonade\tGood Kid\tEnergetic;Friendship;Happy\tright\t\t1797788879619\n" +
        "Sister\tKFlay\tFriendship;Happy;Energetic\tright\t\t1797788731203\n" +
        "wav Good Days\tJuice WRLD\tEnergetic;Bittersweet;Friendship\twrong\tBittersweet;Groovy;Friendship\t1797788716635\n" +
        "I FEEL IT (feat Burna Boy)\tJon Bellion\tFriendship;Bittersweet;Calm\twrong\tBittersweet;Groovy;Friendship\t1797788647313\n" +
        "NLMB What I Claim\tJuice WRLD\tEnergetic;Focus;Friendship\tright\t\t1797788606213\n" +
        "Thicker Than Dust\tKFlay\tFriendship;Bittersweet;Energetic\twrong\tBittersweet;Energetic;Focus;Friendship\t1797788436326\n" +
        "Firebird (Alt Version)\tOwl City\tFriendship;Bittersweet;Calm\tright\t\t1797788330137\n" +
        "Dan\tNoah Kahan\tFriendship;Bittersweet;Calm\tright\t\t1797788314563\n" +
        "Bud Like You\tAJR\tHappy;Friendship;Energetic\tright\t\t1797788227875\n" +
        "1997\tSaint Motel\tFriendship;Bittersweet;Groovy\tright\t\t1797788207870\n" +
        "My Blood\ttwenty one pilots\tFocus;Friendship;Groovy\twrong\tGroovy;Friendship\t1797788120555\n" +
        "Firebird\tOwl City\tBittersweet;Friendship;Energetic\tright\t\t1797788081773\n" +
        "Slide\tJuice WRLD\tEnergetic;Focus;Friendship\twrong\tGroovy;Romantic\t1797788014855\n" +
        "Joe\tAJR\tFriendship;Bittersweet;Groovy\twrong\tBittersweet;Energetic;Friendship\t1797787962491\n" +
        "Together (with G Herbo) [v1]\tJuice WRLD\tEnergetic;Focus;Happy;Friendship\tright\t\t1797787645192\n" +
        "Brooklyn Bridge To Chorus\tThe Strokes\tBittersweet;Energetic\tright\t\t1797787617280\n" +
        "Hate The Other Side\tJuice WRLD\tEnergetic;Focus\tright\t\t1797787604601\n" +
        "I Hate You\tOliver Tree\tEnergetic;Friendship;Bittersweet\tright\t\t1797787552878\n" +
        "wav slide\tJuice WRLD\tFocus;Friendship;Energetic\twrong\tGroovy;Romantic\t1797787166039\n" +
        "Take It Easy\tSurfaces\tHappy;Friendship;Energetic\twrong\tHappy;Energetic;Romantic\t1797786876713\n" +
        "Kelly Time\tOwl City\tBittersweet;Friendship;Energetic\twrong\tHappy;Energetic;Friendship\t1797786839937\n" +
        "He Is the Same\tJon Bellion\tFriendship;Groovy\twrong\tGroovy;Focus\t1797786792440\n" +
        "Tribe (feat. Juice WRLD) [v5]\tJuice WRLD\tEnergetic;Focus;Friendship\tright\t\t1797786617182\n" +
        "Thankfully\tJuice WRLD\tEnergetic;Focus;Happy;Friendship\twrong\tEnergetic;Focus;Friendship\t1797786369952\n" +
        "16 - 04 - 16 (Jack’s Song)\tCavetown\tBittersweet;Friendship;Calm\twrong\tCalm;Friendship;Sad\t1797786281457\n" +
        "No Hook\tJuice WRLD\tFocus;Groovy\tright\t\t1797732636126\n" +
        "Godzilla\tEminem\tEnergetic;Focus\tright\t\t1797732501230\n" +
        "Overcompensate\ttwenty one pilots\tFocus;Groovy\twrong\tEnergetic;Focus\t1797732491681\n" +
        "Candy Paint\tPost Malone\tFocus;Energetic\tright\t\t1797732404521\n" +
        "Whatever\tJuice WRLD\tEnergetic;Focus\twrong\tBittersweet;Romantic\t1797732034909\n" +
        "Nightmare\tJuice WRLD\tFocus;Groovy\twrong\tEnergetic;Focus\t1797731983891\n" +
        "F  k\tOliver Tree\tFocus;Energetic\tright\t\t1797731947286\n" +
        "Rotten\tImagine Dragons\tFocus;Energetic\tright\t\t1797731619815\n" +
        "I've Just Begun\tImagine Dragons\tFocus;Groovy\twrong\tGroovy\t1797730190693\n" +
        "PAINKILL\tKFlay, 2XT & K.Flay\tEnergetic;Focus;Bittersweet\tright\t\t1797730115477\n" +
        "Mr Regular\tOliver Tree\tEnergetic;Focus\tright\t\t1797730087601\n" +
        "Scissor\tJuice WRLD\tEnergetic;Focus\tright\t\t1797730071489\n" +
        "wav BIRDS EYE VIEW\tJuice WRLD\tFocus;Energetic\tright\t\t1797729968314\n" +
        "Double R\tJuice WRLD\tEnergetic;Focus\tright\t\t1797729940131\n" +
        "wav Blade\tJuice WRLD\tEnergetic;Focus\twrong\tEnergetic;Romantic\t1797729932754\n" +
        "Time\tJuice WRLD\tFocus;Energetic\tright\t\t1797729905080\n" +
        "Death Before Dishonor\tTwista\tEnergetic;Focus\tright\t\t1797729876692\n" +
        "Yo-yo\tJuice WRLD\tEnergetic;Focus\twrong\tEnergetic\t1797729693705\n" +
        "Take My Heart Away\tImagine Dragons\tSad;Calm\twrong\tBittersweet;Groovy\t1797813984736\n" +
        "Bugbear\tchloe moriondo\tSad;Groovy\twrong\tBittersweet;Groovy\t1797814164965\n" +
        "Morning In America\tJon Bellion\tSad;Groovy\twrong\tBittersweet;Groovy\t1797814217074\n" +
        "Infernal Pursuit\tChristophe Héral\tSad;Calm\twrong\tEnergetic\t1797814257787\n" +
        "It’s All So Incredibly Loud\tGlass Animals\tSad;Calm\twrong\tGroovy;Sad\t1797814556778\n" +
        "LEMONS (feat Cavetown)\tBrye\tSad;Calm\twrong\tCalm;Romantic;Sad\t1797815022678\n" +
        "Already Dead\tJuice WRLD\tSad;Groovy\tright\t\t1797815254040\n" +
        "A Punch Up at a Wedding\tRadiohead\tSad;Calm\twrong\tBittersweet;Groovy\t1797815316066\n" +
        "wav IT AINT SO\tJuice WRLD\tSad;Romantic;Calm\twrong\tGroovy;Romantic;Sad\t1797815822405\n" +
        "Sewers\tLewis Del Mar\tSad;Groovy\twrong\tCalm;Sad\t1797816223745\n" +
        "I'm Done\tImagine Dragons\tRomantic;Sad;Calm\tright\t\t1797816231209\n" +
        "Soda\tNothing But Thieves\tSad;Groovy\tright\t\t1797816250708\n" +
        "Crying In The Bathroom\tJune\tSad;Calm\tright\t\t1797816261857\n" +
        "Guess Again!\tThom Yorke\tSad;Groovy\tright\t\t1797816336880\n" +
        "Let Me Down\tQuinn XCII\tRomantic;Sad;Groovy\tright\t\t1797816439917\n" +
        "Release\tImagine Dragons\tSad;Calm\tright\t\t1797816463777\n" +
        "Lavaicerink\tCavetown\tSad;Calm\twrong\tCalm;Dreamy;Sad\t1797816488048\n" +
        "Wyrd\tGlass Animals\tDreamy;Sad;Groovy\tright\t\t1797816661092\n" +
        "City Walls\ttwenty one pilots\tSad;Groovy\twrong\tBittersweet;Energetic\t1797816902971\n" +
        "Intruxx\tGlass Animals\tDreamy;Groovy\tright\t\t1797818270459\n" +
        "Levitation\tBeach House\tDreamy;Romantic;Happy;Energetic\twrong\tGroovy;Dreamy;Romantic;Sad\t1797818449264\n" +
        "Identikit\tRadiohead\tSad;Dreamy;Romantic;Calm\twrong\tGroovy;Romantic;Sad\t1797818657114\n" +
        "How to Disappear Completely\tRadiohead\tSad;Calm;Dreamy\twrong\tCalm;Sad\t1797818736306\n" +
        "Zebra\tBeach House\tDreamy;Romantic;Calm\twrong\tGroovy;Dreamy;Romantic\t1797818907436\n"

    private fun p3(): String = "Gods Don’t Pray\tImagine Dragons\tEnergetic;Happy\twrong\tBittersweet;Energetic\t1797819095862\n" +
        "Pay No Mind\tBeach House\tRomantic;Dreamy;Calm\twrong\tCalm;Dreamy;Romantic;Sad\t1797819329662\n" +
        "You Came to Me\tBeach House\tDreamy;Romantic;Bittersweet;Calm\twrong\tCalm;Dreamy;Romantic;Sad\t1797820080951\n" +
        "Drunk In LA\tBeach House\tDreamy;Bittersweet;Groovy\twrong\tGroovy;Dreamy;Sad\t1797820271925\n" +
        "Not From Here\tLast Dinosaurs\tDreamy;Calm\tright\t\t1797820293991\n" +
        "D.A.R.L.I.N.G.\tBeach House\tDreamy;Romantic;Bittersweet;Calm\twrong\tCalm;Dreamy;Romantic;Sad\t1797820486140\n" +
        "Epitaph\tHippo Campus\tRomantic;Dreamy;Bittersweet;Calm\twrong\tGroovy;Dreamy;Romantic;Sad\t1797820569768\n" +
        "Take a Slice\tGlass Animals\tRomantic;Dreamy;Groovy\twrong\tEnergetic;Romantic\t1797820736820\n" +
        "Equal Mind\tBeach House\tRomantic;Dreamy;Energetic\tright\t\t1797820833094\n" +
        "All the Years\tBeach House\tRomantic;Bittersweet;Dreamy;Calm\tright\t\t1797820985943\n" +
        "Infotain Me\tOchre\tDreamy;Groovy\twrong\tHappy;Groovy;Dreamy\t1797821021995\n" +
        "ESP\tBeach House\tBittersweet;Dreamy;Romantic;Energetic\twrong\tBittersweet;Calm;Dreamy\t1797821266807\n" +
        "Codex\tRadiohead\tBittersweet;Calm;Dreamy\tright\t\t1797821447541\n" +
        "Once Twice Melody\tBeach House\tRomantic;Dreamy;Groovy\twrong\tGroovy;Dreamy\t1797821591630\n" +
        "Èkó\tColdplay\tRomantic;Dreamy;Happy;Calm\twrong\tHappy;Calm;Dreamy\t1797821687721\n" +
        "Girl Of The Year\tBeach House\tDreamy;Groovy\twrong\tGroovy;Dreamy;Sad\t1797821717333\n" +
        "Take Care\tBeach House\tRomantic;Dreamy;Groovy\twrong\tBittersweet;Groovy;Dreamy;Romantic\t1797821815666\n" +
        "Real Love\tBeach House\tRomantic;Dreamy;Sad;Calm\twrong\tBittersweet;Calm;Dreamy;Romantic\t1797821860795\n" +
        "Toes\tGlass Animals\tSad;Dreamy;Calm\tright\t\t1797821943571\n" +
        "Ocean Breeze\tSurfaces\tRomantic;Dreamy;Calm\tright\t\t1797821961346\n" +
        "Space Song\tBeach House\tDreamy;Romantic;Calm\twrong\tCalm;Dreamy;Sad\t1797821991770\n" +
        "Pyramid Song\tRadiohead\tDreamy;Bittersweet;Romantic;Calm\twrong\tBittersweet;Calm;Dreamy\t1797822140327\n" +
        "Pana-vision\tThe Smile\tDreamy;Calm;Romantic\twrong\tCalm;Dreamy;Romantic;Sad\t1797822586121\n" +
        "Where The Sunset Goes\tSaint Motel\tDreamy;Bittersweet;Groovy\twrong\tBittersweet;Groovy\t1797822647959\n" +
        "Troublemaker\tBeach House\tRomantic;Dreamy;Sad;Groovy\tright\t\t1797822984609\n" +
        "The Lovely View\tImagine Dragons\tBittersweet;Groovy;Dreamy\twrong\tBittersweet;Groovy\t1797823359740\n" +
        "Routines In The Night\ttwenty one pilots\tDreamy;Groovy;Happy\twrong\tBittersweet;Groovy\t1797823406079\n" +
        "Black Mambo\tGlass Animals\tDreamy;Calm\twrong\tCalm;Dreamy;Sad\t1797823609431\n" +
        "Silver Soul\tBeach House\tDreamy;Groovy\twrong\tBittersweet;Groovy;Dreamy;Romantic\t1797823904001\n" +
        "Cocoa Hooves\tGlass Animals\tSad;Dreamy;Calm\tright\t\t1797824042583\n" +
        "clementine\tHalsey\tRomantic;Dreamy;Bittersweet;Groovy\twrong\tCalm;Romantic;Sad\t1797824084708\n" +
        "Superstar\tBeach House\tRomantic;Bittersweet;Dreamy;Groovy\twrong\tGroovy;Dreamy;Romantic;Sad\t1797824234440\n" +
        "Gooey\tGlass Animals\tDreamy;Romantic;Sad;Calm\tright\t\t1797824482180\n" +
        "Flip\tGlass Animals\tSad;Dreamy;Groovy\tright\t\t1797824684244\n" +
        "Ultimately\tkhai dreams\tRomantic;Bittersweet;Dreamy;Calm\tright\t\t1797824875257\n" +
        "Pools\tGlass Animals\tBittersweet;Romantic;Groovy;Dreamy\tright\t\t1797825440969\n" +
        "Holy Dances\tBeach House\tDreamy;Groovy\twrong\tBittersweet;Groovy;Dreamy;Romantic\t1797825506454\n" +
        "Home Again\tBeach House\tRomantic;Dreamy;Calm\twrong\tBittersweet;Calm;Dreamy;Romantic\t1797825603020\n" +
        "Hot Sugar\tGlass Animals\tBittersweet;Romantic;Dreamy;Groovy\tright\t\t1797825931785\n" +
        "Faust Arp\tRadiohead\tDreamy;Calm\twrong\tCalm;Dreamy;Sad\t1797826217497\n" +
        "Instant Psalm\tThe Smile\tDreamy;Sad;Calm\tright\t\t1797826401398\n" +
        "Waterfalls Coming Out Your Mouth\tGlass Animals\tDreamy;Romantic;Calm\twrong\tGroovy;Dreamy;Romantic\t1797826599608\n" +
        "Become\tBeach House\tDreamy;Romantic;Calm;Happy\twrong\tBittersweet;Calm;Dreamy;Romantic\t1797826637107\n" +
        "PPP\tBeach House\tDreamy;Romantic;Bittersweet;Calm\tright\t\t1797826769351\n" +
        "A Tear in Space (Airlock)\tGlass Animals\tRomantic;Sad;Dreamy;Groovy\twrong\tBittersweet;Energetic;Romantic\t1797827000383\n" +
        "lily's dream\tHOAX\tDreamy;Bittersweet;Calm\tright\t\t1797827130737\n" +
        "Pacifico\tSurfaces\tRomantic;Bittersweet;Dreamy;Groovy\twrong\tBittersweet;Calm\t1797827222012\n" +
        "Tinker Tailor Soldier Sailor Rich Man Poor Man Beggar Man Thief\tRadiohead\tDreamy;Sad;Calm\tright\t\t1797827443461\n" +
        "Rooftops\tSurfaces\tRomantic;Dreamy;Calm\twrong\tHappy;Calm;Romantic\t1797827647749\n" +
        "The Arrangement\tBeach House\tBittersweet;Dreamy;Calm\tright\t\t1797827938665\n" +
        "Myth\tBeach House\tDreamy;Bittersweet;Groovy\tright\t\t1797828327761\n" +
        "Hazel\tCavetown\tRomantic;Happy;Dreamy;Calm\twrong\tBittersweet;Calm;Dreamy\t1797828766293\n" +
        "Master of None\tBeach House\tDreamy;Bittersweet;Calm\twrong\tCalm;Dreamy;Sad\t1797828965655\n" +
        "Black Magic\tBeach House\tDreamy;Calm\twrong\tBittersweet;Calm;Dreamy\t1797829004568\n" +
        "Lose Your Smile\tBeach House\tBittersweet;Dreamy;Calm\twrong\tCalm;Dreamy;Sad\t1797829041796\n" +
        "Many Nights\tBeach House\tRomantic;Dreamy;Calm\twrong\tCalm;Dreamy;Sad\t1797829106620\n" +
        "You Know Me!\tThe Smile\tSad;Dreamy;Calm\tright\t\t1797829127390\n" +
        "Starjumper\tBad Suns\tDreamy;Romantic;Groovy\twrong\tBittersweet;Groovy;Dreamy\t1797829400895\n" +
        "Exxus\tGlass Animals\tDreamy;Calm\tright\t\t1797829421987\n" +
        "Coloratura\tColdplay\tRomantic;Dreamy;Calm\tright\t\t1797829502876\n" +
        "Somewhere Tonight\tBeach House\tDreamy;Romantic;Bittersweet;Calm\twrong\tCalm;Dreamy;Romantic\t1797829544842\n" +
        "Dawn Chorus\tThom Yorke\tDreamy;Romantic;Bittersweet;Calm\twrong\tBittersweet;Calm;Dreamy\t1797829701926\n" +
        "Tokyo Witch\tBeach House\tBittersweet;Dreamy;Calm\twrong\tCalm;Dreamy;Sad\t1797829824284\n" +
        "Right Where It Belongs\tNine Inch Nails\tSad;Dreamy;Calm\tright\t\t1797829951360\n" +
        "Dust In Your Pocket\tGlass Animals\tDreamy;Groovy\twrong\tCalm;Dreamy\t1797830385767\n" +
        "All Your Yeahs\tBeach House\tRomantic;Dreamy;Bittersweet;Calm\twrong\tBittersweet;Calm;Dreamy\t1797830830443\n" +
        "Decks Dark\tRadiohead\tCalm;Dreamy\twrong\tCalm;Dreamy;Sad\t1797830856600\n" +
        "Elephant Boys (Demo)\tHippo Campus\tDreamy;Bittersweet;Groovy\tright\t\t1797830872855\n" +
        "White Moon (iTunes Session)\tBeach House\tRomantic;Bittersweet;Dreamy;Calm\tright\t\t1797831465275\n" +
        "Subterranean Homesick Alien (Remastered)\tRadiohead\tBittersweet;Dreamy;Calm\twrong\tBittersweet;Groovy;Dreamy\t1797831518412\n" +
        "Lemon Glow\tBeach House\tDreamy;Romantic;Groovy\tright\t\t1797831547412\n" +
        "Lover of Mine\tBeach House\tRomantic;Dreamy;Calm\twrong\tBittersweet;Groovy;Dreamy;Romantic\t1797831751737\n" +
        "Islands\tLewis Del Mar\tBittersweet;Dreamy;Calm\twrong\tBittersweet;Calm\t1797832057586\n" +
        "Man in The Moon\tColdplay\tRomantic;Dreamy;Calm\twrong\tHappy;Energetic;Friendship\t1797832114011\n" +
        "On the Sea\tBeach House\tDreamy;Groovy\twrong\tGroovy;Dreamy;Sad\t1797832150732\n" +
        "Beyond Love\tBeach House\tDreamy;Calm\twrong\tCalm;Dreamy;Romantic;Sad\t1797832430249\n" +
        "Dive\tBeach House\tDreamy;Romantic;Groovy\twrong\tGroovy;Dreamy;Romantic;Sad\t1797832642553\n" +
        "Psylla\tGlass Animals\tDreamy;Groovy\tright\t\t1797832779162\n" +
        "Everything In Its Right Place\tRadiohead\tDreamy;Groovy\tright\t\t1797833006777\n" +
        "Cemeteries of London\tColdplay\tDreamy;Bittersweet;Calm\twrong\tGroovy\t1797833154922\n"

    private fun p4(): String = "Real Love (iTunes Session)\tBeach House\tRomantic;Dreamy;Calm\tright\t\t1797833180814\n" +
        "Walk In the Park\tBeach House\tBittersweet;Dreamy;Romantic;Calm\twrong\tBittersweet;Calm;Dreamy\t1797833270870\n" +
        "Heat Waves\tGlass Animals\tRomantic;Bittersweet;Dreamy;Groovy\tright\t\t1797833306857\n" +
        "Daydream - Wetdream - Nightmare\tSaint Motel\tRomantic;Dreamy;Bittersweet;Groovy\twrong\tBittersweet;Groovy;Romantic\t1797833347393\n" +
        "Finale\tBeach House\tDreamy;Bittersweet;Calm\twrong\tBittersweet;Groovy;Dreamy\t1797833391064\n" +
        "Close To Gold\tHippo Campus\tEnergetic;Friendship\twrong\tEnergetic\t1797833487333\n" +
        "Enemy (from the series Arcane League of Legends)\tImagine Dragons, JID, Arcane, League of Legends\tFocus;Energetic\tright\t\t1797833560989\n" +
        "Blastoff (feat. Juice WRLD)\tInternet Money, Trippie Redd, Diplo, Juice WRLD\tFocus;Groovy\twrong\tGroovy;Romantic\t1797833586922\n" +
        "Destiny\tImagine Dragons\tFocus;Energetic\twrong\tGroovy\t1797833605359\n" +
        "Imagine Dragons\tRagged Insomnia\tFocus;Energetic\tright\t\t1797833618349\n" +
        "Hurt Me\tJuice WRLD\tEnergetic\twrong\tGroovy\t1797833687255\n" +
        "Purple Ocean\tJuice WRLD\tEnergetic;Focus\twrong\tGroovy\t1797833753425\n" +
        "Suitcase Full of Cash\tOliver Tree\tFocus;Energetic\twrong\tBittersweet;Groovy\t1797833809442\n" +
        "Bottom From Here\tJuice WRLD\tFocus;Energetic;Happy\twrong\tGroovy;Focus\t1797833855691\n" +
        "Big\tJuice WRLD\tFocus;Energetic\tright\t\t1797833918121\n" +
        "Barry Bonds\tJuice WRLD\tFocus;Energetic\tright\t\t1797833942782\n" +
        "Vicehurt (feat. Ski Mask The Slump God)\tJuice WRLD\tEnergetic;Focus;Happy\tright\t\t1797833976594\n" +
        "Keep Your Eyes Up (v2)\tJuice WRLD\tFocus;Energetic\tright\t\t1797834033316\n" +
        "Bad To The Bone\tJuice WRLD\tFocus;Energetic\twrong\tGroovy;Focus\t1797834080623\n" +
        "Jack Wit' A Bean (with Lil Yachty)\tJuice WRLD\tEnergetic;Focus\twrong\tGroovy;Focus\t1797834160090\n" +
        "Think Twice (with Lil Duke & Young Thug)\tJuice WRLD\tFocus;Energetic\twrong\tGroovy;Focus;Friendship\t1797834232488\n" +
        "wav NO COSTER\tJuice WRLD\tFocus;Energetic\twrong\tGroovy;Focus\t1797834466974\n" +
        "Watch Your Step\tJuice WRLD\tFocus;Energetic\twrong\tGroovy;Focus\t1797834527285\n" +
        "Coordinate\tYoung Dolph\tFocus;Energetic\twrong\tGroovy;Focus\t1797834703010\n" +
        "wav Late Night\tJuice WRLD\tFocus;Energetic\tright\t\t1797834737420\n" +
        "California Caffeine\tStellar\tFocus;Happy;Energetic\twrong\tEnergetic\t1797834932660\n" +
        "Bullet\tImagine Dragons\tFocus;Energetic\twrong\tBittersweet;Energetic\t1797835158732\n" +
        "Find My Way\tkhai dreams\tFocus;Groovy\twrong\tHappy;Groovy\t1797835197636\n" +
        "Between Angels And Insects\tPapa Roach\tEnergetic;Focus\tright\t\t1797835263535\n" +
        "I Like You (A Happier Song) [feat Doja Cat]\tPost Malone\tRomantic;Energetic;Happy\tright\t\t1797836027651\n" +
        "Broken Machine\tNothing But Thieves\tHappy;Groovy\twrong\tBittersweet;Groovy\t1797836062519\n" +
        "I’m Not Famous\tAJR\tHappy;Energetic\tright\t\t1797836091328\n" +
        "TOYOTA\tKFlay, 2XT & K.Flay\tEnergetic;Romantic;Happy\twrong\tEnergetic;Romantic\t1797836117679\n" +
        "Escapism\tCastlecomer\tRomantic;Happy;Energetic\twrong\tBittersweet;Energetic;Romantic\t1797836132227\n" +
        "Interstellar\tLaszlo\tEnergetic;Happy\twrong\tHappy;Energetic;Focus\t1797836282200\n" +
        "AYE AYEEE\tJuice WRLD\tHappy;Groovy\twrong\tHappy;Groovy;Focus\t1797836314846\n" +
        "SomethingToRelaxTo\tJon Bellion\tRomantic;Calm;Happy\twrong\tHappy;Calm\t1797836413851\n" +
        "All the Time\tThe Strokes\tHappy;Groovy\twrong\tBittersweet;Energetic\t1797836449749\n" +
        "Confused (with Lil Yachty)\tJuice WRLD\tBittersweet;Energetic;Groovy;Romantic\twrong\tBittersweet;Groovy;Romantic\t1797836504754\n" +
        "Nobody Gets Me (Like You)\tWallows\tRomantic;Energetic;Happy\tright\t\t1797836530698\n" +
        "The Hating\tLast Dinosaurs\tEnergetic;Happy\twrong\tBittersweet;Energetic\t1797836552751\n" +
        "HOOPLA\tQuinn XCII\tHappy;Energetic\twrong\tHappy;Energetic;Focus\t1797836597002\n" +
        "Bloom\tSurfaces\tRomantic;Happy;Groovy\twrong\tHappy;Calm;Romantic\t1797836663117\n" +
        "Freefall (feat Oliver Tree)\tWhethan\tEnergetic;Happy\twrong\tBittersweet;Energetic\t1797836681713\n" +
        "Humankind\tColdplay\tHappy;Energetic\tright\t\t1797836708296\n" +
        "Fake Denim\tQuinn XCII\tEnergetic;Happy\twrong\tBittersweet;Groovy;Romantic\t1797836727308\n" +
        "Overnight Celebrity (feat Miri Ben-Ari)\tTwista\tEnergetic;Romantic;Happy\twrong\tEnergetic\t1797836833730\n" +
        "I Don't Care\tEd Sheeran\tRomantic;Happy;Energetic\twrong\tBittersweet;Energetic;Romantic\t1797836873090\n" +
        "Call Me When You're Home\tSurfaces\tHappy;Romantic;Energetic\tright\t\t1797836952179\n" +
        "Dead Or Alive\tLast Dinosaurs\tRomantic;Energetic;Happy\twrong\tBittersweet;Energetic;Romantic\t1797836969740\n" +
        "Everybody Loves Me\tOneRepublic\tHappy;Energetic\twrong\tHappy;Energetic;Focus\t1797837059368\n" +
        "Scrawny\tWallows\tHappy;Energetic\twrong\tHappy;Energetic;Focus\t1797837130092\n" +
        "Sunday Best\tSurfaces\tHappy;Energetic\twrong\tHappy;Energetic;Focus\t1797837170822\n" +
        "Have It All\tJason Mraz\tHappy;Romantic;Energetic\tright\t\t1797837223446\n" +
        "Burn by Myself\tDirty Heads\tHappy;Calm\twrong\tHappy;Groovy\t1797837347282\n" +
        "Hide\tJuice WRLD, Seezyn\tEnergetic;Happy\twrong\tBittersweet;Groovy;Romantic\t1797837440141\n" +
        "Cloud\tSurfaces\tHappy;Energetic\twrong\tBittersweet;Energetic;Romantic\t1797837473399\n" +
        "Airbag (Remastered)\tRadiohead\tHappy;Energetic\twrong\tBittersweet;Energetic;Dreamy\t1797837521063\n" +
        "ok ok\thalf•alive\tHappy;Calm\twrong\tBittersweet;Groovy\t1797837644327\n" +
        "It's Been So Long\tKFlay\tEnergetic;Happy\twrong\tHappy;Energetic;Focus\t1797837660458\n" +
        "Crashing (feat Bahari)\tILLENIUM\tEnergetic;Romantic;Happy\twrong\tBittersweet;Energetic;Romantic\t1797837700649\n" +
        "wav fresh air\tJuice WRLD\tRomantic;Happy;Energetic\twrong\tBittersweet;Energetic;Romantic\t1797837764506\n" +
        "High\tSir Sly\tHappy;Energetic\twrong\tHappy;Energetic;Focus\t1797837790512\n" +
        "Kindergarten\tchloe moriondo\tRomantic;Happy;Calm\twrong\tCalm;Romantic;Sad\t1797837822143\n" +
        "Medicine\tBalu Brigada\tRomantic;Happy;Energetic\twrong\tHappy;Groovy;Romantic\t1797837850454\n" +
        "The Modern Age\tThe Strokes\tHappy;Romantic;Groovy\twrong\tBittersweet;Energetic;Romantic\t1797838103766\n" +
        "All Around\tSurfaces\tCalm;Happy\tright\t\t1797838134005\n" +
        "Flintstones\tJuice WRLD\tRomantic;Energetic;Happy\twrong\tBittersweet;Energetic;Romantic\t1797838151616\n" +
        "Sundress\tSurfaces\tRomantic;Happy;Calm\tright\t\t1797838180526\n" +
        "Horizons\tSurfaces\tRomantic;Happy;Calm\tright\t\t1797838215121\n" +
        "Calling After Me\tWallows\tRomantic;Energetic;Happy\twrong\tBittersweet;Energetic;Romantic\t1797838289538\n" +
        "Straightjacket\tQuinn XCII\tGroovy;Happy\twrong\tBittersweet;Groovy;Romantic\t1797838341793\n" +
        "Take On Me\ta-ha\tHappy;Romantic;Energetic\tright\t\t1797838375072\n" +
        "Kamikaze\tOwl City\tEnergetic;Happy\twrong\tHappy;Energetic;Dreamy\t1797838444683\n" +
        "Star\tOliver Tree\tHappy;Energetic\twrong\tHappy;Energetic;Romantic\t1797838511970\n" +
        "Levitate\tImagine Dragons\tEnergetic;Happy\twrong\tHappy;Energetic;Romantic\t1797838541452\n" +
        "Earthquake Weather\tDirty Heads\tHappy;Romantic;Energetic\twrong\tHappy;Energetic;Focus\t1797838614829\n" +
        "Learn How to Surf\tOwl City\tHappy;Energetic\twrong\tHappy;Energetic;Focus\t1797838624816\n" +
        "Gold\tOwl City\tHappy;Energetic;Romantic\tright\t\t1797838675400\n" +
        "Bones (feat OneRepublic)\tGalantis\tEnergetic;Romantic;Happy\tright\t\t1797838693299\n"

    private fun p5(): String = "FOMO (Don't Do Cool Shit)\tQuinn XCII\tRomantic;Happy;Energetic\twrong\tBittersweet;Groovy;Romantic\t1797838752037\n" +
        "Dreamers\tDOUBLECAMP\tRomantic;Happy;Energetic\tright\t\t1797838777593\n" +
        "Monday\tImagine Dragons\tRomantic;Happy;Energetic\tright\t\t1797838790907\n" +
        "Flags\tColdplay\tHappy;Romantic;Energetic\twrong\tHappy;Groovy;Friendship\t1797838863117\n" +
        "Cooking Orders\tJuice WRLD\tHappy;Groovy\twrong\tGroovy;Focus\t1797838993951\n" +
        "Headspace\tDirty Heads\tRomantic;Happy;Energetic\twrong\tHappy;Groovy;Romantic\t1797839032237\n" +
        "Old Town Road\tLil Nas X\tHappy;Energetic\twrong\tHappy;Energetic;Focus\t1797839060998\n" +
        "Golden Hour\tSurfaces\tRomantic;Happy;Groovy\twrong\tBittersweet;Groovy;Romantic\t1797839098678\n" +
        "Why Do You Talk To Me\tQuinn XCII\tRomantic;Happy;Groovy\twrong\tBittersweet;Groovy;Romantic\t1797839130368\n" +
        "(Gourmand Land) The Darktoon Chase\tChristophe Héral, Billy Martin\tEnergetic;Happy\tright\t\t1797839148135\n" +
        "Keys To Your Civic\tLast Dinosaurs\tRomantic;Happy;Energetic\twrong\tBittersweet;Energetic;Romantic\t1797839302737\n" +
        "Big Idea\tAJR\tHappy;Energetic\tright\t\t1797839350229\n" +
        "DARE (feat. Shaun Ryder & Roses Gabor)\tGorillaz, Shaun Ryder, Roses Gabor\tEnergetic;Happy\tright\t\t1797839378790\n" +
        "Knee Deep (feat Jimmy Buffett)\tZac Brown Band\tHappy;Calm\tright\t\t1797839390515\n" +
        "Tokyo Drifting\tGlass Animals\tHappy;Groovy\twrong\tHappy;Energetic;Focus\t1797839625061\n" +
        "24 - 7 - 365\tSurfaces\tHappy\twrong\tHappy;Calm;Romantic\t1797839784171\n" +
        "Bam\tJAŸ-Z, Damian \"Jr. Gong\" Marley\tFocus\twrong\tEnergetic;Focus\t1797839899315\n" +
        "Collide\tJarren Benton, Evans Desir\tFocus\twrong\tEnergetic;Focus\t1797839919745\n"
}
