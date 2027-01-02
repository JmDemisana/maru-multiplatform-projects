package io.maru.nanamireview

/**
 * Built-in starter curriculum combining PE 4: Electronics (Prelims) + ELEX Project Padayon highlights.
 * All formulas, hints, and worked solutions use clean textbook display math ($$...$$).
 */
object BuiltInContent {
    const val PE4_COURSE_ID = "builtin_pe4_elex_prelims"

    fun defaultCourses(): List<ReviewCourse> = listOf(pe4ElectronicsPrelims())

    fun pe4ElectronicsPrelims(): ReviewCourse {
        val u1 = ReviewUnit(
            id = "u1_dc_em",
            courseId = PE4_COURSE_ID,
            title = "Unit 1: DC Circuits & Electromagnetics",
            subtitle = "EE214-V, EE223ECE-V, EE233ECE-V + Padayon Sheets 1 to 4 & 9",
            order = 1,
            accentHex = 0xFF2A7FFFL,
            lessons = listOf(
                ReviewLesson(
                    id = "u1_l1_core",
                    unitId = "u1_dc_em",
                    title = "DC Laws & Resistance",
                    subtitle = "Ohm's Law, stretching, color codes, temperature",
                    order = 1,
                    exercises = listOf(
                        ExerciseItem(
                            id = "u1_e1",
                            type = ExerciseType.MCQ,
                            prompt = "A cylindrical copper wire with \$R_1 = 8\\ \\Omega\$ is stretched uniformly to \$2.5\\times\$ its original length at constant volume. What is its new resistance?",
                            options = listOf("\$20\\ \\Omega\$", "\$40\\ \\Omega\$", "\$50\\ \\Omega\$", "\$64\\ \\Omega\$"),
                            correctIndex = 2,
                            explanation = "Stretching at constant volume scales length by \$k\$ and shrinks area by \$1/k\$, so resistance scales by \$k^2\$:\n\$\$R_2 = k^2 R_1 = (2.5)^2 (8\\ \\Omega) = 50\\ \\Omega\$\$",
                            mentalModel = "Pulling clay thinner makes the path longer and narrower at the same time, squaring the change in resistance.",
                            formulaHint = "R_2 = k^2 R_1",
                            topicTag = "Wire Stretching"
                        ),
                        ExerciseItem(
                            id = "u1_e2",
                            type = ExerciseType.FILL_IN,
                            prompt = "A \$15\\text{ A}\$ current enters a parallel pair of \$10\\ \\Omega\$ and \$5\\ \\Omega\$ resistors. How many Amperes flow through the \$10\\ \\Omega\$ resistor?",
                            acceptedAnswers = listOf("5", "5.0", "5A", "5.0A"),
                            unitHint = "Amperes (A)",
                            explanation = "Current divider always puts the opposite resistor in the numerator:\n\$\$I_{10\\Omega} = I_T \\cdot \\frac{R_2}{R_1 + R_2} = 15 \\cdot \\frac{5}{10 + 5} = 5.0\\text{ A}\$\$",
                            mentalModel = "Current favors the easier path. The \$10\\ \\Omega\$ branch is twice as hard to pass, so it only gets one third of \$15\\text{ A}\$.",
                            formulaHint = "I_1 = I_T \\cdot \\frac{R_2}{R_1 + R_2}",
                            topicTag = "Current Divider"
                        ),
                        ExerciseItem(
                            id = "u1_e3",
                            type = ExerciseType.MCQ,
                            prompt = "An annealed copper coil (\$T_0 = 234.5^\\circ\\text{C}\$) measures \$40\\ \\Omega\$ at \$20^\\circ\\text{C}\$. What is its resistance at \$80^\\circ\\text{C}\$?",
                            options = listOf("\$44.80\\ \\Omega\$", "\$49.43\\ \\Omega\$", "\$52.10\\ \\Omega\$", "\$56.25\\ \\Omega\$"),
                            correctIndex = 1,
                            explanation = "Use the inferred absolute zero ratio for copper:\n\$\$R_2 = R_1 \\cdot \\frac{T_0 + T_2}{T_0 + T_1} = 40 \\cdot \\frac{234.5 + 80}{234.5 + 20} = 49.43\\ \\Omega\$\$",
                            mentalModel = "Metals have a Positive Temperature Coefficient: hotter atoms vibrate harder and scatter electrons more.",
                            formulaHint = "\\frac{R_2}{R_1} = \\frac{T_0 + T_2}{T_0 + T_1}",
                            topicTag = "Temp Coefficient"
                        ),
                        ExerciseItem(
                            id = "u1_e4",
                            type = ExerciseType.FLASHCARD,
                            prompt = "From Padayon Sheet 2: What is the 4-band resistor color code order from 0 to 9, and tolerance for Gold vs Silver?",
                            backAnswer = "0 Black, 1 Brown, 2 Red, 3 Orange, 4 Yellow, 5 Green, 6 Blue, 7 Violet, 8 Gray, 9 White.\nGold = \$\\pm 5\\%\$, Silver = \$\\pm 10\\%\$, No band = \$\\pm 20\\%\$.",
                            explanation = "First two bands give significant digits, 3rd band is multiplier \$10^n\$, and 4th band is tolerance.",
                            mentalModel = "BBROYGBVGW: Big Boys Race Our Young Girls But Violet Generally Wins.",
                            topicTag = "Color Code"
                        )
                    )
                ),
                ReviewLesson(
                    id = "u1_l2_theorems",
                    unitId = "u1_dc_em",
                    title = "Network Theorems",
                    subtitle = "Thevenin, Norton, Wye Delta, Max Power",
                    order = 2,
                    exercises = listOf(
                        ExerciseItem(
                            id = "u1_e5",
                            type = ExerciseType.MCQ,
                            prompt = "A \$30\\text{ V}\$ source feeds \$R_1 = 12\\ \\Omega\$ to Node A. \$R_2 = 6\\ \\Omega\$ goes from A to GND, and \$R_3 = 6\\ \\Omega\$ goes from A to output terminal a. Find \$P_{\\max}\$ deliverable across a-b.",
                            options = listOf("\$1.50\\text{ W}\$", "\$2.50\\text{ W}\$", "\$5.00\\text{ W}\$", "\$10.00\\text{ W}\$"),
                            correctIndex = 1,
                            explanation = "Step 1: Find open-circuit voltage and Thevenin resistance:\n\$\$V_{\\text{th}} = 30 \\cdot \\frac{6}{12 + 6} = 10\\text{ V}\$\$\n\$\$R_{\\text{th}} = (12 \\parallel 6) + 6 = 4 + 6 = 10\\ \\Omega\$\$\nStep 2: Apply DC Maximum Power Transfer:\n\$\$P_{\\max} = \\frac{V_{\\text{th}}^2}{4 R_{\\text{th}}} = \\frac{10^2}{4(10)} = 2.50\\text{ W}\$\$",
                            mentalModel = "Thevenin wraps an entire messy network behind one clean interface: one voltage source in series with one internal resistor.",
                            formulaHint = "P_{\\max} = \\frac{V_{\\text{th}}^2}{4 R_{\\text{th}}}",
                            topicTag = "Thevenin & Max Power"
                        ),
                        ExerciseItem(
                            id = "u1_e6",
                            type = ExerciseType.FILL_IN,
                            prompt = "Three equal \$12\\ \\Omega\$ resistors are wired in balanced Wye (\$Y\$). What is the resistance of each branch in the equivalent Delta (\$\\Delta\$)?",
                            acceptedAnswers = listOf("36", "36 ohm", "36ohm"),
                            unitHint = "Ohms",
                            explanation = "Balanced Wye to Delta multiplies each branch by 3:\n\$\$R_\\Delta = 3 R_Y = 3(12\\ \\Omega) = 36\\ \\Omega\$\$",
                            mentalModel = "Delta resistors look bigger individually because current has parallel paths around the triangle.",
                            formulaHint = "R_\\Delta = 3 R_Y",
                            topicTag = "Wye Delta"
                        ),
                        ExerciseItem(
                            id = "u1_e7",
                            type = ExerciseType.TRAP_SPOTTER,
                            prompt = "Board Claim: When solving a 2-source DC circuit by Superposition, compute \$P_1\$ from Source 1 and \$P_2\$ from Source 2, then add \$P_{\\text{total}} = P_1 + P_2\$.",
                            isTrapStatement = true,
                            trapFix = "TRAP! Power is nonlinear (\$P = I^2 R\$). Sum linear currents or voltages from each pass FIRST, then compute total power:\n\$\$P_{\\text{total}} = (I_1 + I_2)^2 R \\neq I_1^2 R + I_2^2 R\$\$",
                            explanation = "Superposition applies strictly to linear quantities (voltage and current), never directly to power.",
                            mentalModel = "Squaring a sum includes the cross term \$2 I_1 I_2\$, which separate power passes completely drop.",
                            topicTag = "Superposition"
                        ),
                        ExerciseItem(
                            id = "u1_e8",
                            type = ExerciseType.MCQ,
                            prompt = "What is the power transfer efficiency of any DC circuit operating at Maximum Power Transfer (\$R_L = R_{\\text{th}}\$)?",
                            options = listOf("25%", "50%", "75%", "100%"),
                            correctIndex = 1,
                            explanation = "When \$R_L = R_{\\text{th}}\$, identical current flows through two equal resistances:\n\$\$\\eta = \\frac{R_L}{R_{\\text{th}} + R_L} = \\frac{R_{\\text{th}}}{2 R_{\\text{th}}} = 50\\%\$\$",
                            mentalModel = "Maximum power transfer maximizes output watts to the load, not battery efficiency.",
                            topicTag = "Max Power Transfer"
                        )
                    )
                ),
                ReviewLesson(
                    id = "u1_l3_transients",
                    unitId = "u1_dc_em",
                    title = "RC, RL & RLC Transients",
                    subtitle = "Time constants, energy, 2nd-order damping",
                    order = 3,
                    exercises = listOf(
                        ExerciseItem(
                            id = "u1_e9",
                            type = ExerciseType.MCQ,
                            prompt = "An uncharged \$50\\ \\mu\\text{F}\$ capacitor in series with \$20\\text{ k}\\Omega\$ connects across \$24\\text{ V}\$ DC at \$t = 0\$. Find \$v_C\$ at \$t = 2\\text{ s}\$.",
                            options = listOf("\$15.17\\text{ V}\$", "\$18.42\\text{ V}\$", "\$20.75\\text{ V}\$", "\$22.80\\text{ V}\$"),
                            correctIndex = 2,
                            explanation = "First compute the RC time constant, then plug into the charging curve:\n\$\$\\tau = R C = (20\\times 10^3)(50\\times 10^{-6}) = 1.0\\text{ s}\$\$\n\$\$v_C(2) = 24\\left(1 - e^{-2/1}\\right) = 24(0.8647) = 20.75\\text{ V}\$\$",
                            mentalModel = "An RC transient is an exponential easing curve from start voltage to steady state; \$2\\tau\$ reaches 86.5%.",
                            formulaHint = "x(t) = x(\\infty) + \\left[x(0^+) - x(\\infty)\\right] e^{-t/\\tau}",
                            topicTag = "RC Transients"
                        ),
                        ExerciseItem(
                            id = "u1_e10",
                            type = ExerciseType.FILL_IN,
                            prompt = "A \$4\\text{ H}\$ inductor in series with \$6\\ \\Omega\$ connects to \$36\\text{ V}\$ DC. How many Joules of energy are stored at steady state?",
                            acceptedAnswers = listOf("72", "72J", "72 J"),
                            unitHint = "Joules (J)",
                            explanation = "At DC steady state, an ideal inductor acts as a short circuit:\n\$\$I_{\\text{ss}} = \\frac{36\\text{ V}}{6\\ \\Omega} = 6\\text{ A}\$\$\n\$\$W_L = \\frac{1}{2} L I_{\\text{ss}}^2 = \\frac{1}{2}(4)(6^2) = 72\\text{ J}\$\$",
                            mentalModel = "Inductors resist current changes; once steady state settles, voltage across the coil drops to zero.",
                            formulaHint = "W_L = \\frac{1}{2} L I^2",
                            topicTag = "Inductor Energy"
                        ),
                        ExerciseItem(
                            id = "u1_e11",
                            type = ExerciseType.MATCH_PAIRS,
                            prompt = "Match each transient & damping benchmark (Padayon Sheet 4) to its exact condition:",
                            pairs = listOf(
                                MatchPair("1 time constant (\$1\\tau\$)", "63.2% charged / 36.8% left"),
                                MatchPair("5 time constants (\$5\\tau\$)", "99.3% (DC steady state)"),
                                MatchPair("Series RLC Overdamped", "\$\\alpha > \\omega_0\$"),
                                MatchPair("Series RLC Underdamped", "\$\\alpha < \\omega_0\$ (oscillates)")
                            ),
                            explanation = "In 2nd-order RLC circuits, damping compares neper frequency \$\\alpha\$ against natural frequency \$\\omega_0\$.",
                            mentalModel = "Critical damping (\$\\alpha = \\omega_0\$) gives the fastest settle with zero overshoot.",
                            topicTag = "Transient Benchmarks"
                        ),
                        ExerciseItem(
                            id = "u1_e12",
                            type = ExerciseType.TRAP_SPOTTER,
                            prompt = "Board Claim: Two capacitors in series add directly just like resistors in series (\$C_{\\text{eq}} = C_1 + C_2\$).",
                            isTrapStatement = true,
                            trapFix = "TRAP! Capacitors combine opposite to resistors. Series capacitors combine like parallel resistors:\n\$\$\\frac{1}{C_{\\text{eq}}} = \\frac{1}{C_1} + \\frac{1}{C_2}\$\$",
                            explanation = "Putting plates in series widens effective dielectric distance \$d\$, lowering total capacitance.",
                            topicTag = "Capacitor Networks"
                        )
                    )
                ),
                ReviewLesson(
                    id = "u1_l4_em_boss",
                    unitId = "u1_dc_em",
                    title = "Electromagnetics Boss",
                    subtitle = "Capacitance, magnetic circuits, coupled coils",
                    order = 4,
                    exercises = listOf(
                        ExerciseItem(
                            id = "u1_e13",
                            type = ExerciseType.MCQ,
                            prompt = "A parallel-plate capacitor has area \$100\\text{ cm}^2\$, separation \$0.5\\text{ mm}\$, and dielectric \$\\varepsilon_r = 5\$. Find \$C\$.",
                            options = listOf("\$88.54\\text{ pF}\$", "\$442.70\\text{ pF}\$", "\$885.40\\text{ pF}\$", "\$1770.80\\text{ pF}\$"),
                            correctIndex = 2,
                            explanation = "Convert \$A = 100\\times 10^{-4} = 0.01\\text{ m}^2\$ and \$d = 0.5\\times 10^{-3}\\text{ m}\$:\n\$\$C = \\frac{\\varepsilon_0 \\varepsilon_r A}{d} = \\frac{(8.854\\times 10^{-12})(5)(0.01)}{5\\times 10^{-4}} = 885.40\\text{ pF}\$\$",
                            mentalModel = "Always convert \$\\text{cm}^2\$ to \$\\text{m}^2\$ by multiplying by \$10^{-4}\$, never \$10^{-2}\$.",
                            formulaHint = "C = \\frac{\\varepsilon_0 \\varepsilon_r A}{d}",
                            topicTag = "Electrostatics"
                        ),
                        ExerciseItem(
                            id = "u1_e14",
                            type = ExerciseType.FILL_IN,
                            prompt = "Two coils \$L_1 = 16\\text{ mH}\$ and \$L_2 = 25\\text{ mH}\$ are wired in SERIES AIDING with \$k = 0.5\$. Find equivalent inductance in mH.",
                            acceptedAnswers = listOf("61", "61mH", "61 mH"),
                            unitHint = "mH",
                            explanation = "Find mutual inductance first, then add \$+2M\$ for series aiding:\n\$\$M = k\\sqrt{L_1 L_2} = 0.5\\sqrt{16 \\times 25} = 10\\text{ mH}\$\$\n\$\$L_{\\text{eq}} = L_1 + L_2 + 2M = 16 + 25 + 20 = 61\\text{ mH}\$\$",
                            mentalModel = "Series aiding pushes magnetic flux in the same direction, reinforcing total inductance by \$+2M\$.",
                            formulaHint = "L_{\\text{eq}} = L_1 + L_2 \\pm 2k\\sqrt{L_1 L_2}",
                            topicTag = "Coupled Inductors"
                        ),
                        ExerciseItem(
                            id = "u1_e15",
                            type = ExerciseType.MCQ,
                            prompt = "A \$400\$-turn coil carrying \$1.5\\text{ A}\$ is wound on a core with reluctance \$3 \\times 10^5\\text{ At/Wb}\$. Find the magnetic flux \$\\Phi\$.",
                            options = listOf("\$0.5\\text{ mWb}\$", "\$1.0\\text{ mWb}\$", "\$2.0\\text{ mWb}\$", "\$4.0\\text{ mWb}\$"),
                            correctIndex = 2,
                            explanation = "Apply Magnetic Ohm's Law:\n\$\$\\mathcal{F} = N I = (400)(1.5) = 600\\text{ At}\$\$\n\$\$\\Phi = \\frac{\\mathcal{F}}{\\mathcal{R}} = \\frac{600}{3 \\times 10^5} = 2.0\\text{ mWb}\$\$",
                            mentalModel = "Magnetic circuits obey Ohm's Law: Flux = MMF / Reluctance, mirroring \$I = V/R\$.",
                            formulaHint = "\\Phi = \\frac{N I}{\\mathcal{R}}",
                            topicTag = "Magnetic Circuits"
                        ),
                        ExerciseItem(
                            id = "u1_e16",
                            type = ExerciseType.MATCH_PAIRS,
                            prompt = "Match each Electric Circuit quantity to its exact Magnetic Circuit analog:",
                            pairs = listOf(
                                MatchPair("Voltage (\$V\$)", "MMF (\$\\mathcal{F} = N I\$, At)"),
                                MatchPair("Current (\$I\$)", "Magnetic Flux (\$\\Phi\$, Wb)"),
                                MatchPair("Resistance (\$R\$)", "Reluctance (\$\\mathcal{R}\$, At/Wb)"),
                                MatchPair("Conductance (\$G\$)", "Permeance (\$\\mathcal{P}\$, Wb/At)")
                            ),
                            explanation = "Every magnetic circuit calculation maps 1:1 onto DC Ohm's Law.",
                            topicTag = "Magnetic Analogy"
                        )
                    )
                )
            )
        )

        val u2 = ReviewUnit(
            id = "u2_ac_mach",
            courseId = PE4_COURSE_ID,
            title = "Unit 2: AC Circuits, 3-Phase & Machines",
            subtitle = "EE224-V, ECE322-V + Padayon Sheets 5 to 8",
            order = 2,
            accentHex = 0xFFA78BFAL,
            lessons = listOf(
                ReviewLesson(
                    id = "u2_l1_ac_power",
                    unitId = "u2_ac_mach",
                    title = "Phasors & AC Power",
                    subtitle = "RMS, waveforms, complex power, PF correction",
                    order = 1,
                    exercises = listOf(
                        ExerciseItem(
                            id = "u2_e1",
                            type = ExerciseType.MCQ,
                            prompt = "An AC load has \$v(t) = 170\\sin(377t)\\text{ V}\$ and \$i(t) = 10\\sin(377t - 60^\\circ)\\text{ A}\$. What is the real power consumed?",
                            options = listOf("\$425\\text{ W}\$", "\$736\\text{ W}\$", "\$850\\text{ W}\$", "\$1700\\text{ W}\$"),
                            correctIndex = 0,
                            explanation = "Since 170 and 10 are peak amplitudes, divide by 2:\n\$\$P = \\frac{1}{2} V_m I_m \\cos\\theta = \\frac{1}{2}(170)(10)\\cos(60^\\circ) = 425\\text{ W}\$\$",
                            mentalModel = "Time-domain sinusoids give peak values, never RMS. Each RMS conversion divides by \$\\sqrt{2}\$, so their product divides by 2.",
                            formulaHint = "P = \\frac{1}{2} V_m I_m \\cos\\theta = V_{\\text{rms}} I_{\\text{rms}} \\cos\\theta",
                            topicTag = "AC Power"
                        ),
                        ExerciseItem(
                            id = "u2_e2",
                            type = ExerciseType.FILL_IN,
                            prompt = "A \$12\\text{ kW}\$ inductive load runs at \$0.60\$ lagging PF. How many kVAR of parallel capacitance brings PF up to \$0.80\$ lagging?",
                            acceptedAnswers = listOf("7", "7.0", "7.00", "7 kVAR", "7kVAR"),
                            unitHint = "kVAR",
                            explanation = "With \$\\tan(\\arccos 0.6) = \\frac{4}{3}\$ and \$\\tan(\\arccos 0.8) = \\frac{3}{4}\$:\n\$\$Q_C = P\\left(\\tan\\theta_1 - \\tan\\theta_2\\right) = 12\\left(\\frac{4}{3} - \\frac{3}{4}\\right) = 7.00\\text{ kVAR}\$\$",
                            mentalModel = "Parallel capacitors supply leading reactive power locally so the utility line carries less wasted current.",
                            formulaHint = "Q_C = P\\left(\\tan\\theta_1 - \\tan\\theta_2\\right)",
                            topicTag = "PF Correction"
                        ),
                        ExerciseItem(
                            id = "u2_e3",
                            type = ExerciseType.MATCH_PAIRS,
                            prompt = "Match each waveform (Padayon Sheet 5) to its exact RMS value:",
                            pairs = listOf(
                                MatchPair("Full-Wave Sine", "\$V_m / \\sqrt{2} = 0.707 V_m\$"),
                                MatchPair("Half-Wave Sine", "\$V_m / 2 = 0.500 V_m\$"),
                                MatchPair("Triangular / Sawtooth", "\$V_m / \\sqrt{3} = 0.577 V_m\$"),
                                MatchPair("Symmetric Square Wave", "\$V_m\$ (Form Factor = 1.0)")
                            ),
                            explanation = "These four RMS formulas cover 95% of PRC AC waveform questions.",
                            topicTag = "Waveforms Table"
                        ),
                        ExerciseItem(
                            id = "u2_e4",
                            type = ExerciseType.TRAP_SPOTTER,
                            prompt = "Board Claim: For an AC source with \$Z_{\\text{th}} = 4 + j3\\ \\Omega\$, an unconstrained complex load gets maximum power when \$Z_L = 4 + j3\\ \\Omega\$.",
                            isTrapStatement = true,
                            trapFix = "TRAP! AC Max Power Transfer requires the complex conjugate so reactances cancel:\n\$\$Z_L = Z_{\\text{th}}^* = 4 - j3\\ \\Omega\$\$",
                            explanation = "Canceling \$+j3\$ with \$-j3\$ brings the loop into resonance, leaving purely resistive transfer.",
                            formulaHint = "Z_L = Z_{\\text{th}}^* = R_{\\text{th}} - j X_{\\text{th}}",
                            topicTag = "AC Max Power"
                        )
                    )
                ),
                ReviewLesson(
                    id = "u2_l2_resonance",
                    unitId = "u2_ac_mach",
                    title = "Resonance & 3-Phase",
                    subtitle = "Series/parallel Q, bandwidth, Wye/Delta, Blondel",
                    order = 2,
                    exercises = listOf(
                        ExerciseItem(
                            id = "u2_e5",
                            type = ExerciseType.MCQ,
                            prompt = "A series RLC circuit has \$R = 5\\ \\Omega\$, \$L = 25\\text{ mH}\$, and \$C = 10\\ \\mu\\text{F}\$. Find \$f_r\$, \$Q\$, and \$BW\$.",
                            options = listOf("318.3 Hz, Q = 10, BW = 31.83 Hz", "318.3 Hz, Q = 5, BW = 63.66 Hz", "636.6 Hz, Q = 10, BW = 63.66 Hz", "159.2 Hz, Q = 20, BW = 7.96 Hz"),
                            correctIndex = 0,
                            explanation = "Compute resonant frequency, series quality factor, and bandwidth:\n\$\$f_r = \\frac{1}{2\\pi\\sqrt{LC}} = \\frac{1}{2\\pi\\sqrt{(25\\times 10^{-3})(10\\times 10^{-6})}} = 318.31\\text{ Hz}\$\$\n\$\$Q_s = \\frac{1}{R}\\sqrt{\\frac{L}{C}} = \\frac{1}{5}\\sqrt{\\frac{25\\times 10^{-3}}{10\\times 10^{-6}}} = 10\$\$\n\$\$BW = \\frac{f_r}{Q_s} = \\frac{318.31}{10} = 31.83\\text{ Hz}\$\$",
                            mentalModel = "Higher Q means a sharper audio EQ spike and narrower bandwidth.",
                            formulaHint = "f_r = \\frac{1}{2\\pi\\sqrt{LC}}\nQ_s = \\frac{1}{R}\\sqrt{\\frac{L}{C}}\nBW = \\frac{f_r}{Q}",
                            topicTag = "Series Resonance"
                        ),
                        ExerciseItem(
                            id = "u2_e6",
                            type = ExerciseType.FILL_IN,
                            prompt = "A balanced Wye 3-phase load has \$V_P = 120\\text{ V}_{\\text{rms}}\$ and draws \$12\\text{ A}\$ per phase at \$0.80\$ lagging PF. Find total 3-phase power in Watts.",
                            acceptedAnswers = listOf("3456", "3456W", "3456 W"),
                            unitHint = "Watts (W)",
                            explanation = "Balanced 3-phase power equals 3 times single-phase power:\n\$\$P_T = 3 V_P I_P \\cos\\theta = 3(120)(12)(0.80) = 3456\\text{ W}\$\$",
                            mentalModel = "Balanced 3-phase power is simply 3 times the power of one phase.",
                            formulaHint = "P_T = \\sqrt{3}\\, V_L I_L \\cos\\theta = 3 V_P I_P \\cos\\theta",
                            topicTag = "Three-Phase Power"
                        ),
                        ExerciseItem(
                            id = "u2_e7",
                            type = ExerciseType.MCQ,
                            prompt = "In a two-wattmeter test of a balanced 3-phase inductive load, \$W_1 = 2000\\text{ W}\$ and \$W_2 = 0\\text{ W}\$. What is the load power factor?",
                            options = listOf("0.00", "0.50", "0.707", "0.866"),
                            correctIndex = 1,
                            explanation = "Apply the two-wattmeter phase tangent formula:\n\$\$\\tan\\theta = \\sqrt{3}\\,\\frac{W_1 - W_2}{W_1 + W_2} = \\sqrt{3}\\,\\frac{2000 - 0}{2000 + 0} = \\sqrt{3} \\implies \\theta = 60^\\circ\$\$\n\$\$\\text{PF} = \\cos(60^\\circ) = 0.50\$\$",
                            mentalModel = "Memorize the 3 landmarks: PF = 1 (\$W_1 = W_2\$), PF = 0.5 (one reads 0), PF < 0.5 (one reads negative).",
                            formulaHint = "\\tan\\theta = \\sqrt{3}\\,\\frac{W_1 - W_2}{W_1 + W_2}",
                            topicTag = "Two-Wattmeter"
                        ),
                        ExerciseItem(
                            id = "u2_e8",
                            type = ExerciseType.FLASHCARD,
                            prompt = "State Blondel's Theorem (Padayon Sheet 7) for K-wire polyphase power measurement.",
                            backAnswer = "The total power supplied by a \$K\$-wire AC system can always be measured accurately by \$(K - 1)\$ wattmeters (e.g., 2 wattmeters for a 3-wire system).",
                            explanation = "That is why the Two-Wattmeter method works for both balanced and unbalanced 3-wire loads.",
                            topicTag = "Blondel's Theorem"
                        )
                    )
                ),
                ReviewLesson(
                    id = "u2_l3_transformers",
                    unitId = "u2_ac_mach",
                    title = "Transformers Mastery",
                    subtitle = "Turns ratio, impedance reflection, tests, efficiency",
                    order = 3,
                    exercises = listOf(
                        ExerciseItem(
                            id = "u2_e9",
                            type = ExerciseType.FILL_IN,
                            prompt = "An ideal transformer has \$N_1 = 2000\$ primary turns and \$N_2 = 200\$ secondary turns. A \$15\\ \\Omega\$ secondary load reflects as how many ohms on the primary?",
                            acceptedAnswers = listOf("1500", "1500 ohm", "1.5k", "1.5 kohm"),
                            unitHint = "Ohms",
                            explanation = "Reflected impedance scales with the square of the turns ratio:\n\$\$a = \\frac{N_1}{N_2} = \\frac{2000}{200} = 10\$\$\n\$\$Z_1 = a^2 Z_2 = (10)^2(15\\ \\Omega) = 1500\\ \\Omega\$\$",
                            mentalModel = "Voltage steps up by \$a\$ while current steps down by \$a\$, so impedance \$V/I\$ scales by \$a^2\$.",
                            formulaHint = "Z_1 = \\left(\\frac{N_1}{N_2}\\right)^2 Z_2",
                            topicTag = "Impedance Reflection"
                        ),
                        ExerciseItem(
                            id = "u2_e10",
                            type = ExerciseType.MCQ,
                            prompt = "A transformer has \$V_{\\text{NL}} = 240\\text{ V}\$ and \$V_{\\text{FL}} = 230\\text{ V}\$. What is its percent voltage regulation?",
                            options = listOf("4.17%", "4.35%", "4.55%", "5.00%"),
                            correctIndex = 1,
                            explanation = "Always divide by full-load voltage \$V_{\\text{FL}}\$:\n\$\$\\%\\text{VR} = \\frac{V_{\\text{NL}} - V_{\\text{FL}}}{V_{\\text{FL}}} \\times 100\\% = \\frac{240 - 230}{230} \\times 100\\% = 4.35\\%\$\$",
                            mentalModel = "Percent voltage regulation always uses full-load voltage in the denominator, never no-load voltage.",
                            formulaHint = "\\%\\text{VR} = \\frac{V_{\\text{NL}} - V_{\\text{FL}}}{V_{\\text{FL}}} \\times 100\\%",
                            topicTag = "Voltage Regulation"
                        ),
                        ExerciseItem(
                            id = "u2_e11",
                            type = ExerciseType.MCQ,
                            prompt = "A transformer has core loss \$P_{\\text{core}} = 200\\text{ W}\$ and full-load copper loss \$P_{\\text{cu,fl}} = 800\\text{ W}\$. At what % of full load does maximum efficiency occur?",
                            options = listOf("25%", "50%", "70.7%", "100%"),
                            correctIndex = 1,
                            explanation = "Efficiency peaks when variable copper loss equals constant core loss:\n\$\$x_{\\max} = \\sqrt{\\frac{P_{\\text{core}}}{P_{\\text{cu,fl}}}} = \\sqrt{\\frac{200}{800}} = 0.50 = 50\\%\$\$",
                            mentalModel = "Core loss stays flat while copper loss climbs as \$x^2\$; efficiency peaks right where the two losses match.",
                            formulaHint = "x_{\\max} = \\sqrt{\\frac{P_{\\text{core}}}{P_{\\text{cu,fl}}}}",
                            topicTag = "Transformer Efficiency"
                        ),
                        ExerciseItem(
                            id = "u2_e12",
                            type = ExerciseType.MATCH_PAIRS,
                            prompt = "Match each Transformer test or equation to what it determines:",
                            pairs = listOf(
                                MatchPair("Open-Circuit Test (LV side)", "Core / Iron loss (constant)"),
                                MatchPair("Short-Circuit Test (HV side)", "Full-load Copper loss (\$x^2\$)"),
                                MatchPair("EMF Equation", "\$E = 4.44\\, f N \\Phi_{\\max}\$"),
                                MatchPair("Leading PF Load", "Can cause negative %VR")
                            ),
                            explanation = "OC test applies rated voltage at no load; SC test applies rated current at tiny voltage.",
                            topicTag = "Transformer Tests"
                        )
                    )
                ),
                ReviewLesson(
                    id = "u2_l4_machines_boss",
                    unitId = "u2_ac_mach",
                    title = "Motors & Generators Boss",
                    subtitle = "DC shunt/series, Lap vs Wave, AC induction slip",
                    order = 4,
                    exercises = listOf(
                        ExerciseItem(
                            id = "u2_e13",
                            type = ExerciseType.MCQ,
                            prompt = "A 4-pole, \$60\\text{ Hz}\$ 3-phase induction motor rotates at \$1710\\text{ rpm}\$. Find its slip \$s\$ and rotor frequency \$f_r\$.",
                            options = listOf("2.5%, 1.5 Hz", "4.0%, 2.4 Hz", "5.0%, 3.0 Hz", "6.0%, 3.6 Hz"),
                            correctIndex = 2,
                            explanation = "Find synchronous speed first, then slip and rotor frequency:\n\$\$N_s = \\frac{120 f}{P} = \\frac{120(60)}{4} = 1800\\text{ rpm}\$\$\n\$\$s = \\frac{N_s - N_r}{N_s} = \\frac{1800 - 1710}{1800} = 5.0\\%\$\$\n\$\$f_r = s \\cdot f = (0.05)(60) = 3.0\\text{ Hz}\$\$",
                            mentalModel = "Slip measures how far behind the rotating stator magnetic field the rotor lags; without slip, zero rotor current is induced.",
                            formulaHint = "N_s = \\frac{120 f}{P}\ns = \\frac{N_s - N_r}{N_s}\nf_r = s f",
                            topicTag = "Induction Motors"
                        ),
                        ExerciseItem(
                            id = "u2_e14",
                            type = ExerciseType.FILL_IN,
                            prompt = "A DC shunt generator delivers \$48\\text{ A}\$ at \$V_t = 240\\text{ V}\$. \$R_{\\text{sh}} = 120\\ \\Omega\$ and \$R_a = 0.2\\ \\Omega\$. Find generated EMF \$E_g\$ in Volts.",
                            acceptedAnswers = listOf("250", "250.0", "250V", "250 V"),
                            unitHint = "Volts (V)",
                            explanation = "Add shunt field current to load current, then add internal armature drop:\n\$\$I_{\\text{sh}} = \\frac{240}{120} = 2\\text{ A} \\implies I_a = 48 + 2 = 50\\text{ A}\$\$\n\$\$E_g = V_t + I_a R_a = 240 + (50)(0.2) = 250.0\\text{ V}\$\$",
                            mentalModel = "In a generator, internal \$E_g\$ must be higher than terminal \$V_t\$ to overcome the \$I_a R_a\$ drop.",
                            formulaHint = "E_g = V_t + I_a R_a",
                            topicTag = "DC Generators"
                        ),
                        ExerciseItem(
                            id = "u2_e15",
                            type = ExerciseType.TRAP_SPOTTER,
                            prompt = "Board Claim: It is completely safe to start and run a DC Series Motor with zero mechanical load attached to its shaft.",
                            isTrapStatement = true,
                            trapFix = "TRAP! At no load, \$I_a \\to 0\$ so field flux \$\\Phi \\to 0\$. Because speed \$N \\propto \\frac{1}{\\Phi}\$, a DC Series Motor runs away to destructive overspeed!",
                            explanation = "Always couple a DC series motor directly to a load so flux never collapses.",
                            topicTag = "DC Series Motor"
                        ),
                        ExerciseItem(
                            id = "u2_e16",
                            type = ExerciseType.MCQ,
                            prompt = "In a DC machine EMF equation \$E = \\frac{P \\Phi Z N}{60 a}\$, what is \$a\$ for a 6-pole Wave-wound armature?",
                            options = listOf("1", "2", "3", "6"),
                            correctIndex = 1,
                            explanation = "Wave winding always has \$a = 2\$ parallel paths regardless of pole count (Lap winding has \$a = P\$).",
                            mentalModel = "Memory hook: Lap = Poles (\$a = P\$), Wave = 2 (high voltage, low current).",
                            topicTag = "Armature Windings"
                        )
                    )
                )
            )
        )

        val u3 = ReviewUnit(
            id = "u3_diodes",
            courseId = PE4_COURSE_ID,
            title = "Unit 3: Semiconductors & Diode Circuits",
            subtitle = "ECE224-V Part 1 + Padayon Sheets 15 to 18",
            order = 3,
            accentHex = 0xFF2DD4BFL,
            lessons = listOf(
                ReviewLesson(
                    id = "u3_l1_semi",
                    unitId = "u3_diodes",
                    title = "Semiconductor Physics",
                    subtitle = "Band gap, doping, Mass Action, temp effects",
                    order = 1,
                    exercises = listOf(
                        ExerciseItem(
                            id = "u3_e1",
                            type = ExerciseType.MCQ,
                            prompt = "Silicon at \$300\\text{ K}\$ (\$n_i = 1.5\\times 10^{10}\\text{ cm}^{-3}\$) is doped with \$N_A = 3\\times 10^{15}\\text{ cm}^{-3}\$ acceptors. Find minority electron concentration \$n\$.",
                            options = listOf("\$5.0\\times 10^4\\text{ cm}^{-3}\$", "\$7.5\\times 10^4\\text{ cm}^{-3}\$", "\$2.25\\times 10^5\\text{ cm}^{-3}\$", "\$3.0\\times 10^{15}\\text{ cm}^{-3}\$"),
                            correctIndex = 1,
                            explanation = "Apply the Mass-Action Law (\$n \\cdot p = n_i^2\$):\n\$\$n = \\frac{n_i^2}{N_A} = \\frac{(1.5\\times 10^{10})^2}{3\\times 10^{15}} = 7.5\\times 10^4\\text{ cm}^{-3}\$\$",
                            mentalModel = "Flooding the crystal with holes increases recombination, pushing minority electrons down so \$n \\cdot p\$ stays locked at \$n_i^2\$.",
                            formulaHint = "n \\cdot p = n_i^2",
                            topicTag = "Mass Action Law"
                        ),
                        ExerciseItem(
                            id = "u3_e2",
                            type = ExerciseType.FILL_IN,
                            prompt = "Find the AC dynamic resistance \$r_d\$ (in ohms) of a Silicon diode conducting \$5\\text{ mA}\$ DC at \$300\\text{ K}\$ (\$V_T = 26\\text{ mV}\$).",
                            acceptedAnswers = listOf("5.2", "5.2 ohm", "5.2ohm"),
                            unitHint = "Ohms",
                            explanation = "Divide thermal voltage by DC forward current:\n\$\$r_d = \\frac{V_T}{I_D} = \\frac{26\\text{ mV}}{5\\text{ mA}} = 5.2\\ \\Omega\$\$",
                            mentalModel = "Higher forward DC current moves you onto a steeper part of the diode curve, lowering AC resistance.",
                            formulaHint = "r_d = \\frac{26\\text{ mV}}{I_D}",
                            topicTag = "Diode Resistance"
                        ),
                        ExerciseItem(
                            id = "u3_e3",
                            type = ExerciseType.MATCH_PAIRS,
                            prompt = "Match each semiconductor concept to its exact value or rule:",
                            pairs = listOf(
                                MatchPair("Silicon Band Gap & \$V_K\$", "1.1 eV, 0.7 V"),
                                MatchPair("Germanium Band Gap & \$V_K\$", "0.67 eV, 0.3 V"),
                                MatchPair("N-type Donors (Group V)", "P, As, Sb (Pentavalent)"),
                                MatchPair("Reverse Leakage \$I_S\$ Temp Rule", "Doubles every \$+10^\\circ\\text{C}\$")
                            ),
                            explanation = "Also remember barrier potential \$V_K\$ drops by roughly \$2\\text{ mV}/^\\circ\\text{C}\$.",
                            topicTag = "Semiconductor Facts"
                        ),
                        ExerciseItem(
                            id = "u3_e4",
                            type = ExerciseType.MCQ,
                            prompt = "Which breakdown mechanism dominates in Zener diodes rated BELOW \$5\\text{ V}\$, and what is its temperature coefficient?",
                            options = listOf("Avalanche, Positive TC", "Avalanche, Negative TC", "Zener tunneling, Negative TC", "Zener tunneling, Positive TC"),
                            correctIndex = 2,
                            explanation = "Below \$5\\text{ V}\$, heavily doped narrow junctions break down by quantum tunneling (Zener effect) with a Negative Temperature Coefficient (NTC).",
                            mentalModel = "Around \$5.1\\text{ V}\$ to \$5.6\\text{ V}\$, Zener (NTC) and Avalanche (PTC) cancel out for near-zero temperature drift.",
                            topicTag = "Zener vs Avalanche"
                        )
                    )
                ),
                ReviewLesson(
                    id = "u3_l2_rectifiers",
                    unitId = "u3_diodes",
                    title = "Rectifiers & Filters",
                    subtitle = "HWR, CT-FWR, Bridge, PIV, capacitor ripple",
                    order = 2,
                    exercises = listOf(
                        ExerciseItem(
                            id = "u3_e5",
                            type = ExerciseType.MCQ,
                            prompt = "An unfiltered Silicon Full-Wave Bridge Rectifier is fed by a \$20\\text{ V}_{\\text{rms}}\$ secondary. Accounting for \$0.7\\text{ V}\$ diode drops, find \$V_{\\text{dc}}\$.",
                            options = listOf("\$12.73\\text{ V}\$", "\$17.12\\text{ V}\$", "\$17.56\\text{ V}\$", "\$18.01\\text{ V}\$"),
                            correctIndex = 1,
                            explanation = "Convert secondary RMS to peak, subtract TWO Silicon diode drops (\$1.4\\text{ V}\$), then compute full-wave average:\n\$\$V_{p(\\text{out})} = 20\\sqrt{2} - 2(0.7) = 28.28 - 1.4 = 26.88\\text{ V}\$\$\n\$\$V_{\\text{dc}} = \\frac{2 V_{p(\\text{out})}}{\\pi} = \\frac{2(26.88)}{\\pi} = 17.12\\text{ V}\$\$",
                            mentalModel = "A bridge rectifier puts TWO diodes in series with the load during every half cycle, costing \$1.4\\text{ V}\$.",
                            formulaHint = "V_{p(\\text{out})} = V_m - 1.4\\text{ V}\nV_{\\text{dc}} = \\frac{2 V_{p(\\text{out})}}{\\pi}",
                            topicTag = "Bridge Rectifier"
                        ),
                        ExerciseItem(
                            id = "u3_e6",
                            type = ExerciseType.FILL_IN,
                            prompt = "A \$60\\text{ Hz}\$ full-wave rectifier has \$V_{p(\\text{out})} = 20\\text{ V}\$ across \$R_L = 2\\text{ k}\\Omega\$ filtered by \$C = 250\\ \\mu\\text{F}\$. Find filtered \$V_{\\text{dc}}\$ in Volts.",
                            acceptedAnswers = listOf("19.83", "19.8", "19.83V", "19.83 V"),
                            unitHint = "Volts (V)",
                            explanation = "Remember full-wave ripple frequency doubles to \$f_r = 120\\text{ Hz}\$:\n\$\$V_{r(pp)} = \\frac{V_p}{f_r R_L C} = \\frac{20}{(120)(2000)(250\\times 10^{-6})} = 0.333\\text{ V}\$\$\n\$\$V_{\\text{dc}} = V_p - \\frac{V_{r(pp)}}{2} = 20 - 0.167 = 19.83\\text{ V}\$\$",
                            mentalModel = "The filter capacitor tops up at every peak (120 times per second for full wave) and gently sags between peaks.",
                            formulaHint = "V_{r(pp)} = \\frac{V_p}{f_r R_L C}\nV_{\\text{dc}} = V_p - \\frac{V_{r(pp)}}{2}",
                            topicTag = "Capacitor Filter"
                        ),
                        ExerciseItem(
                            id = "u3_e7",
                            type = ExerciseType.TRAP_SPOTTER,
                            prompt = "Board Claim: For the same DC output voltage, a Center-Tapped FWR requires HALF the diode PIV rating of a Bridge FWR.",
                            isTrapStatement = true,
                            trapFix = "TRAP! It is the exact opposite: Center-Tapped PIV is TWICE as large as Bridge PIV:\n\$\$\\text{PIV}_{\\text{CT}} = 2 V_{m(\\text{half})} \\quad \\text{vs.} \\quad \\text{PIV}_{\\text{Bridge}} = V_m\$\$",
                            explanation = "During reverse bias in a center-tapped rectifier, the OFF diode blocks the full end-to-end secondary voltage.",
                            topicTag = "Rectifier PIV"
                        ),
                        ExerciseItem(
                            id = "u3_e8",
                            type = ExerciseType.MATCH_PAIRS,
                            prompt = "Match each rectifier spec to its exact ideal value:",
                            pairs = listOf(
                                MatchPair("HWR Max Efficiency & Ripple", "40.6%, \$r = 1.21\$"),
                                MatchPair("FWR Max Efficiency & Ripple", "81.2%, \$r = 0.482\$"),
                                MatchPair("FWR Ripple Frequency (60 Hz in)", "120 Hz (\$2 f_{\\text{in}}\$)"),
                                MatchPair("Triangular Ripple RMS", "\$V_{r(pp)} / (2\\sqrt{3})\$")
                            ),
                            explanation = "Full-wave doubles efficiency and ripple frequency while cutting ripple factor by more than half.",
                            topicTag = "Rectifier Metrics"
                        )
                    )
                ),
                ReviewLesson(
                    id = "u3_l3_clip_clamp",
                    unitId = "u3_diodes",
                    title = "Clippers & Clampers",
                    subtitle = "3-step clamper method, biased limiters",
                    order = 3,
                    exercises = listOf(
                        ExerciseItem(
                            id = "u3_e9",
                            type = ExerciseType.MCQ,
                            prompt = "A \$12\\text{ V}\$ peak (\$+12\\text{ V}\$ to \$-12\\text{ V}\$) sine wave feeds an ideal NEGATIVE clamper. What are the output peaks?",
                            options = listOf("\$0\\text{ V}\$ and \$+24\\text{ V}\$", "\$0\\text{ V}\$ and \$-24\\text{ V}\$", "\$+12\\text{ V}\$ and \$0\\text{ V}\$", "\$-12\\text{ V}\$ and \$+12\\text{ V}\$"),
                            correctIndex = 1,
                            explanation = "A negative clamper shifts the wave downward, clamping the top peak at \$0\\text{ V}\$ while keeping the full \$24\\text{ V}_{pp}\$ swing down to \$-24\\text{ V}\$.",
                            mentalModel = "Clippers chop amplitude; Clampers always have a series capacitor and slide the waveform vertically while preserving \$V_{pp}\$.",
                            topicTag = "Clampers"
                        ),
                        ExerciseItem(
                            id = "u3_e10",
                            type = ExerciseType.MCQ,
                            prompt = "A \$10\\text{ V}\$ peak sine wave feeds a POSITIVE clamper using a practical Silicon diode (\$0.7\\text{ V}\$). What are the output peaks?",
                            options = listOf("\$0\\text{ V}\$ and \$+20\\text{ V}\$", "\$-0.7\\text{ V}\$ and \$+19.3\\text{ V}\$", "\$+0.7\\text{ V}\$ and \$+20.7\\text{ V}\$", "\$-0.7\\text{ V}\$ and \$+10\\text{ V}\$"),
                            correctIndex = 1,
                            explanation = "During the negative charging half cycle, the forward-biased Si diode holds the negative peak at \$-0.7\\text{ V}\$. Preserving the \$20\\text{ V}_{pp}\$ swing pushes the top peak to \$+19.3\\text{ V}\$.",
                            mentalModel = "Sanity check: \$19.3 - (-0.7) = 20.0\\text{ V}_{pp}\$, matching the input swing.",
                            topicTag = "Practical Clamper"
                        ),
                        ExerciseItem(
                            id = "u3_e11",
                            type = ExerciseType.FLASHCARD,
                            prompt = "What is the 3-step speedrun method to solve ANY biased or unbiased Clamper circuit?",
                            backAnswer = "1) Start on the half cycle that turns the diode ON to find \$v_{\\text{out}}\$ and capacitor voltage \$V_C\$ by KVL.\n2) Switch to the opposite peak (diode OFF) and apply KVL with that exact \$V_C\$.\n3) Sanity check: output \$V_{pp}\$ MUST equal input \$V_{pp}\$!",
                            explanation = "Starting on the diode-ON half cycle immediately locks in \$V_C\$ without guessing.",
                            topicTag = "Clamper Speedrun"
                        )
                    )
                ),
                ReviewLesson(
                    id = "u3_l4_zener_boss",
                    unitId = "u3_diodes",
                    title = "Zeners & Special Diodes Boss",
                    subtitle = "Step 0 trap, power limits, Schottky/Varactor/Tunnel",
                    order = 4,
                    exercises = listOf(
                        ExerciseItem(
                            id = "u3_e12",
                            type = ExerciseType.MCQ,
                            prompt = "A Zener regulator has \$V_{\\text{in}} = 12\\text{ V}\$, \$V_Z = 10\\text{ V}\$, \$R_S = 1\\text{ k}\\Omega\$, \$R_L = 2\\text{ k}\\Omega\$. Find \$V_{\\text{out}}\$ and \$I_Z\$.",
                            options = listOf("\$10.0\\text{ V},\\ 0\\text{ mA}\$", "\$10.0\\text{ V},\\ 2.0\\text{ mA}\$", "\$8.0\\text{ V},\\ 0\\text{ mA}\$", "\$6.0\\text{ V},\\ 1.0\\text{ mA}\$"),
                            correctIndex = 2,
                            explanation = "Always run Step 0 (remove Zener and check the divider voltage):\n\$\$V_{L(\\text{open})} = V_{\\text{in}} \\cdot \\frac{R_L}{R_S + R_L} = 12 \\cdot \\frac{2\\text{ k}\\Omega}{1\\text{ k}\\Omega + 2\\text{ k}\\Omega} = 8.0\\text{ V} < V_Z\$\$\nBecause \$8.0\\text{ V} < 10\\text{ V}\$, the Zener stays OFF (\$I_Z = 0\\text{ mA}\$ and \$V_{\\text{out}} = 8.0\\text{ V}\$).",
                            mentalModel = "A Zener spillway only opens if the voltage actually reaches \$V_Z\$.",
                            formulaHint = "V_{L(\\text{open})} = V_{\\text{in}} \\cdot \\frac{R_L}{R_S + R_L} \\ge V_Z",
                            topicTag = "Zener Step 0 Trap"
                        ),
                        ExerciseItem(
                            id = "u3_e13",
                            type = ExerciseType.FILL_IN,
                            prompt = "A Zener regulator has \$V_{\\text{in}} = 24\\text{ V}\$, \$V_Z = 12\\text{ V}\$, \$R_S = 300\\ \\Omega\$, \$R_L = 600\\ \\Omega\$. Find Zener power dissipation \$P_Z\$ in mW.",
                            acceptedAnswers = listOf("240", "240mW", "240 mW", "0.24W", "0.24"),
                            unitHint = "mW",
                            explanation = "Step 0 confirms \$V_{L(\\text{open})} = 16\\text{ V} > 12\\text{ V}\$ (ON), so:\n\$\$I_S = \\frac{24 - 12}{300} = 40\\text{ mA}, \\quad I_L = \\frac{12}{600} = 20\\text{ mA}\$\$\n\$\$I_Z = I_S - I_L = 20\\text{ mA} \\implies P_Z = V_Z I_Z = (12)(20\\text{ mA}) = 240\\text{ mW}\$\$",
                            formulaHint = "I_Z = I_S - I_L\nP_Z = V_Z I_Z",
                            topicTag = "Zener Power"
                        ),
                        ExerciseItem(
                            id = "u3_e14",
                            type = ExerciseType.MATCH_PAIRS,
                            prompt = "Match each Special Purpose Diode to its defining physics:",
                            pairs = listOf(
                                MatchPair("Schottky Diode", "Metal-N junction, ultra-fast switch, ~0.3 V"),
                                MatchPair("Varactor Diode", "Reverse-biased voltage-controlled capacitor"),
                                MatchPair("Tunnel (Esaki) Diode", "Negative resistance region (microwave osc)"),
                                MatchPair("PIN Diode", "Intrinsic layer RF switch / attenuator")
                            ),
                            explanation = "Special diodes appear as guaranteed conceptual points on almost every PRC ELEX exam.",
                            topicTag = "Special Diodes"
                        )
                    )
                )
            )
        )

        val u4 = ReviewUnit(
            id = "u4_bjt_fet",
            courseId = PE4_COURSE_ID,
            title = "Unit 4: BJT & FET DC Biasing",
            subtitle = "ECE224-V Part 2 + Padayon Sheets 19 to 26",
            order = 4,
            accentHex = 0xFFF59E0BL,
            lessons = listOf(
                ReviewLesson(
                    id = "u4_l1_bjt_core",
                    unitId = "u4_bjt_fet",
                    title = "BJT Physics & Regions",
                    subtitle = "Alpha/beta, doping order, 4 operating modes",
                    order = 1,
                    exercises = listOf(
                        ExerciseItem(
                            id = "u4_e1",
                            type = ExerciseType.FILL_IN,
                            prompt = "A BJT has DC current gain \$\\beta = 199\$. Calculate its exact common-base current gain \$\\alpha\$.",
                            acceptedAnswers = listOf("0.995", ".995"),
                            unitHint = "Unitless (0 to 1)",
                            explanation = "Convert common-emitter gain to common-base gain:\n\$\$\\alpha = \\frac{\\beta}{\\beta + 1} = \\frac{199}{200} = 0.995\$\$",
                            mentalModel = "Alpha is always slightly below 1 because emitter current splits into 99.5% collector and 0.5% base.",
                            formulaHint = "\\alpha = \\frac{\\beta}{\\beta + 1}",
                            topicTag = "BJT Gains"
                        ),
                        ExerciseItem(
                            id = "u4_e2",
                            type = ExerciseType.MATCH_PAIRS,
                            prompt = "Match each BJT Operating Region to its BE and BC junction bias states:",
                            pairs = listOf(
                                MatchPair("Active (Amplifier)", "BE Forward, BC Reverse"),
                                MatchPair("Saturation (Closed Switch)", "BE Forward, BC Forward"),
                                MatchPair("Cutoff (Open Switch)", "BE Reverse, BC Reverse"),
                                MatchPair("Reverse Active", "BE Reverse, BC Forward")
                            ),
                            explanation = "Knowing these four bias states unlocks every BJT troubleshooting question.",
                            topicTag = "BJT Regions"
                        ),
                        ExerciseItem(
                            id = "u4_e3",
                            type = ExerciseType.MCQ,
                            prompt = "From Padayon Sheet 19: Rank the BJT regions by (1) Physical Area and (2) Doping Concentration from largest to smallest.",
                            options = listOf(
                                "Area: E > C > B | Doping: C > E > B",
                                "Area: C > E > B | Doping: E > C > B",
                                "Area: C > B > E | Doping: E > B > C",
                                "Area: E > B > C | Doping: C > B > E"
                            ),
                            correctIndex = 1,
                            explanation = "Collector has the largest physical area (to dissipate heat); Emitter is the most heavily doped (to inject carriers); Base is thin and lightly doped.",
                            mentalModel = "Area = C > E > B (Collector = Cooler). Doping = E > C > B (Emitter = Injector).",
                            topicTag = "BJT Structure"
                        ),
                        ExerciseItem(
                            id = "u4_e4",
                            type = ExerciseType.MCQ,
                            prompt = "An NPN BJT switch (\$\\beta = 80\$, \$V_{CE(\\text{sat})} = 0.2\\text{ V}\$) has \$V_{CC} = 12\\text{ V}\$ and \$R_C = 1.2\\text{ k}\\Omega\$. Find minimum \$I_B\$ for hard saturation.",
                            options = listOf("\$98.3\\ \\mu\\text{A}\$", "\$122.9\\ \\mu\\text{A}\$", "\$150.0\\ \\mu\\text{A}\$", "\$245.8\\ \\mu\\text{A}\$"),
                            correctIndex = 1,
                            explanation = "Compute collector saturation current, then divide by \$\\beta\$:\n\$\$I_{C(\\text{sat})} = \\frac{V_{CC} - V_{CE(\\text{sat})}}{R_C} = \\frac{12 - 0.2}{1.2\\text{ k}\\Omega} = 9.833\\text{ mA}\$\$\n\$\$I_{B(\\min)} = \\frac{I_{C(\\text{sat})}}{\\beta} = \\frac{9.833\\text{ mA}}{80} = 122.9\\ \\mu\\text{A}\$\$",
                            mentalModel = "Check saturation first before trusting \$I_C = \\beta I_B\$; once \$I_B \\ge I_{B(\\min)}\$, \$I_C\$ caps at \$I_{C(\\text{sat})}\$.",
                            formulaHint = "I_{B(\\min)} = \\frac{I_{C(\\text{sat})}}{\\beta}",
                            topicTag = "BJT Saturation"
                        )
                    )
                ),
                ReviewLesson(
                    id = "u4_l2_bjt_bias",
                    unitId = "u4_bjt_fet",
                    title = "BJT Bias Topologies",
                    subtitle = "Fixed, Emitter, Collector-FB, Voltage Divider & S",
                    order = 2,
                    exercises = listOf(
                        ExerciseItem(
                            id = "u4_e5",
                            type = ExerciseType.MCQ,
                            prompt = "An emitter-stabilized Si NPN circuit has \$V_{CC} = 15\\text{ V}\$, \$R_B = 330\\text{ k}\\Omega\$, \$R_C = 2\\text{ k}\\Omega\$, \$R_E = 1\\text{ k}\\Omega\$, \$\\beta = 100\$. Find \$V_{CE}\$.",
                            options = listOf("\$3.85\\text{ V}\$", "\$5.01\\text{ V}\$", "\$6.42\\text{ V}\$", "\$8.36\\text{ V}\$"),
                            correctIndex = 1,
                            explanation = "Solve base current with reflected emitter resistance \$(\\beta + 1)R_E\$:\n\$\$I_B = \\frac{V_{CC} - 0.7}{R_B + (\\beta + 1)R_E} = \\frac{14.3}{330\\text{k} + 101\\text{k}} = 33.18\\ \\mu\\text{A}\$\$\n\$\$I_C = 3.318\\text{ mA}, \\quad I_E = 3.351\\text{ mA}\$\$\n\$\$V_{CE} = 15 - (3.318)(2) - (3.351)(1) = 5.01\\text{ V}\$\$",
                            formulaHint = "I_B = \\frac{V_{CC} - 0.7}{R_B + (\\beta + 1) R_E}",
                            topicTag = "Emitter Bias"
                        ),
                        ExerciseItem(
                            id = "u4_e6",
                            type = ExerciseType.FILL_IN,
                            prompt = "A Si NPN voltage-divider circuit has \$V_{CC} = 20\\text{ V}\$, \$R_1 = 40\\text{ k}\\Omega\$, \$R_2 = 10\\text{ k}\\Omega\$, \$R_C = 3\\text{ k}\\Omega\$, \$R_E = 1.5\\text{ k}\\Omega\$, \$\\beta = 150\$. Find \$V_{CE}\$ (approx method).",
                            acceptedAnswers = listOf("10.1", "10.10", "10.1V", "10.10V"),
                            unitHint = "Volts (V)",
                            explanation = "Rule check: \$\\beta R_E = 225\\text{ k}\\Omega \\ge 10 R_2 (100\\text{ k}\\Omega)\$ passes!\n\$\$V_B = 20 \\cdot \\frac{10}{40 + 10} = 4.0\\text{ V} \\implies V_E = 4.0 - 0.7 = 3.3\\text{ V}\$\$\n\$\$I_E = \\frac{3.3\\text{ V}}{1.5\\text{ k}\\Omega} = 2.20\\text{ mA} \\implies V_{CE} = 20 - 2.2(3 + 1.5) = 10.10\\text{ V}\$\$",
                            mentalModel = "When \$\\beta R_E \\ge 10 R_2\$, the base draws so little current that \$R_1\$ and \$R_2\$ act like a clean unloaded voltage divider.",
                            formulaHint = "\\beta R_E \\ge 10 R_2\nV_B = V_{CC}\\frac{R_2}{R_1 + R_2}",
                            topicTag = "Voltage Divider Bias"
                        ),
                        ExerciseItem(
                            id = "u4_e7",
                            type = ExerciseType.MATCH_PAIRS,
                            prompt = "Match each BJT Stability Factor (Padayon Sheet 20) to its exact rule:",
                            pairs = listOf(
                                MatchPair("\$S(I_{CO}) = dI_C / dI_{CO}\$", "Unitless (Fixed Bias = \$\\beta + 1\$)"),
                                MatchPair("\$S(V_{BE}) = dI_C / dV_{BE}\$", "Siemens (A/V)"),
                                MatchPair("\$S(\\beta) = dI_C / d\\beta\$", "Amperes (A)"),
                                MatchPair("Voltage Divider Bias", "Best thermal stability (\$S \\to 1\$)")
                            ),
                            explanation = "Lower stability factor \$S\$ means less Q-point drift as temperature changes.",
                            topicTag = "Stability Factors"
                        ),
                        ExerciseItem(
                            id = "u4_e8",
                            type = ExerciseType.TRAP_SPOTTER,
                            prompt = "Board Claim: If active-region NPN math yields \$V_{CE} = -2.4\\text{ V}\$, the collector is simply \$2.4\\text{ V}\$ below the emitter.",
                            isTrapStatement = true,
                            trapFix = "TRAP! A negative \$V_{CE}\$ with positive \$V_{CC}\$ is impossible in an NPN circuit. It proves the BJT is in SATURATION (\$V_{CE} \\approx 0.2\\text{ V}\$, \$I_C = I_{C(\\text{sat})}\$)!",
                            explanation = "Whenever active math goes negative, clamp at \$V_{CE(\\text{sat})} = 0.2\\text{ V}\$.",
                            topicTag = "Saturation Trap"
                        )
                    )
                ),
                ReviewLesson(
                    id = "u4_l3_jfet",
                    unitId = "u4_bjt_fet",
                    title = "JFET Biasing & gm",
                    subtitle = "Shockley equation, self-bias quadratics, transconductance",
                    order = 3,
                    exercises = listOf(
                        ExerciseItem(
                            id = "u4_e9",
                            type = ExerciseType.MCQ,
                            prompt = "An N-channel JFET with \$I_{DSS} = 10\\text{ mA}\$ and \$V_P = -5\\text{ V}\$ is fixed biased at \$V_{GS} = -2\\text{ V}\$. Find \$I_D\$.",
                            options = listOf("\$1.60\\text{ mA}\$", "\$3.60\\text{ mA}\$", "\$4.00\\text{ mA}\$", "\$6.00\\text{ mA}\$"),
                            correctIndex = 1,
                            explanation = "Plug directly into Shockley's quadratic equation:\n\$\$I_D = I_{DSS}\\left(1 - \\frac{V_{GS}}{V_P}\\right)^2 = 10\\left(1 - \\frac{-2}{-5}\\right)^2 = 10(0.6)^2 = 3.60\\text{ mA}\$\$",
                            mentalModel = "JFETs are voltage-controlled valves with \$I_G = 0\\text{ A}\$; more negative \$V_{GS}\$ pinches the channel narrower.",
                            formulaHint = "I_D = I_{DSS}\\left(1 - \\frac{V_{GS}}{V_P}\\right)^2",
                            topicTag = "Shockley Equation"
                        ),
                        ExerciseItem(
                            id = "u4_e10",
                            type = ExerciseType.FILL_IN,
                            prompt = "An N-channel JFET (\$I_{DSS} = 16\\text{ mA}\$, \$V_P = -4\\text{ V}\$) is self-biased with \$R_S = 500\\ \\Omega\$. Find quiescent drain current \$I_D\$ in mA.",
                            acceptedAnswers = listOf("4", "4.0", "4.00", "4mA", "4 mA"),
                            unitHint = "mA",
                            explanation = "Substitute \$V_{GS} = -I_D R_S = -0.5 I_D\$ (in mA) into Shockley's equation:\n\$\$I_D = 16\\left(1 - \\frac{I_D}{8}\\right)^2 \\implies I_D^2 - 20 I_D + 64 = 0\$\$\n\$\$(I_D - 4)(I_D - 16) = 0 \\implies I_D = 4.00\\text{ mA}\$\$\nReject \$16\\text{ mA}\$ because it gives \$V_{GS} = -8\\text{ V}\$, beyond pinch-off!",
                            mentalModel = "Always reject the extraneous quadratic root where \$|V_{GS}| > |V_P|\$ or \$I_D > I_{DSS}\$.",
                            formulaHint = "V_{GS} = -I_D R_S\nI_D = I_{DSS}\\left(1 - \\frac{V_{GS}}{V_P}\\right)^2",
                            topicTag = "JFET Self-Bias"
                        ),
                        ExerciseItem(
                            id = "u4_e11",
                            type = ExerciseType.MCQ,
                            prompt = "For that same JFET (\$I_{DSS} = 16\\text{ mA}\$, \$V_P = -4\\text{ V}\$) operating at \$V_{GS} = -2\\text{ V}\$, find its transconductance \$g_m\$.",
                            options = listOf("\$2.00\\text{ mS}\$", "\$4.00\\text{ mS}\$", "\$6.00\\text{ mS}\$", "\$8.00\\text{ mS}\$"),
                            correctIndex = 1,
                            explanation = "Find maximum transconductance \$g_{m0}\$ first, then scale by the Q-point:\n\$\$g_{m0} = \\frac{2 I_{DSS}}{|V_P|} = \\frac{2(16\\text{ mA})}{4\\text{ V}} = 8.0\\text{ mS}\$\$\n\$\$g_m = g_{m0}\\left(1 - \\frac{V_{GS}}{V_P}\\right) = 8.0\\left(1 - \\frac{2}{4}\\right) = 4.00\\text{ mS}\$\$",
                            formulaHint = "g_{m0} = \\frac{2 I_{DSS}}{|V_P|}\ng_m = g_{m0}\\left(1 - \\frac{V_{GS}}{V_P}\\right)",
                            topicTag = "JFET Transconductance"
                        )
                    )
                ),
                ReviewLesson(
                    id = "u4_l4_mosfet_boss",
                    unitId = "u4_bjt_fet",
                    title = "MOSFET & Comparison Boss",
                    subtitle = "D-MOSFET, E-MOSFET, BJT vs FET thermal physics",
                    order = 4,
                    exercises = listOf(
                        ExerciseItem(
                            id = "u4_e12",
                            type = ExerciseType.FILL_IN,
                            prompt = "An N-channel E-MOSFET has \$V_{GS(\\text{th})} = 3\\text{ V}\$ and \$I_{D(\\text{on})} = 8\\text{ mA}\$ at \$V_{GS(\\text{on})} = 5\\text{ V}\$. Find \$I_D\$ (in mA) when \$V_{GS} = 6\\text{ V}\$.",
                            acceptedAnswers = listOf("18", "18.0", "18mA", "18 mA"),
                            unitHint = "mA",
                            explanation = "Solve device constant \$k\$ first, then evaluate at \$V_{GS} = 6\\text{ V}\$:\n\$\$k = \\frac{I_{D(\\text{on})}}{\\left(V_{GS(\\text{on})} - V_{GS(\\text{th})}\\right)^2} = \\frac{8}{(5 - 3)^2} = 2.0\\text{ mA/V}^2\$\$\n\$\$I_D = k\\left(V_{GS} - V_{GS(\\text{th})}\\right)^2 = 2.0(6 - 3)^2 = 18.0\\text{ mA}\$\$",
                            mentalModel = "E-MOSFETs are normally OFF (no \$I_{DSS}\$) and only turn on once \$V_{GS}\$ exceeds threshold \$V_{GS(\\text{th})}\$.",
                            formulaHint = "I_D = k\\left(V_{GS} - V_{GS(\\text{th})}\\right)^2",
                            topicTag = "E-MOSFET"
                        ),
                        ExerciseItem(
                            id = "u4_e13",
                            type = ExerciseType.MCQ,
                            prompt = "What is the drain current \$I_D\$ of a zero-biased D-MOSFET (\$V_{GS} = 0\\text{ V}\$)?",
                            options = listOf("\$0\\text{ mA}\$", "\$0.5\\, I_{DSS}\$", "\$I_{DSS}\$", "\$2\\, I_{DSS}\$"),
                            correctIndex = 2,
                            explanation = "A D-MOSFET has a built-in physical channel at \$V_{GS} = 0\\text{ V}\$, so Shockley gives:\n\$\$I_D = I_{DSS}(1 - 0)^2 = I_{DSS}\$\$",
                            topicTag = "D-MOSFET"
                        ),
                        ExerciseItem(
                            id = "u4_e14",
                            type = ExerciseType.MATCH_PAIRS,
                            prompt = "Match each transistor family to its defining board-exam trait:",
                            pairs = listOf(
                                MatchPair("BJT", "Current-controlled, bipolar, NTC thermal runaway risk"),
                                MatchPair("JFET", "Depletion-only, reverse PN gate, \$I_G = 0\$"),
                                MatchPair("D-MOSFET", "Depletion & Enhancement modes, supports \$V_{GS} = 0\$"),
                                MatchPair("E-MOSFET", "Normally OFF, \$V_{GS} > V_{\\text{th}}\$, PTC self-limiting")
                            ),
                            explanation = "MOSFETs resist thermal runaway because channel resistance \$R_{DS(\\text{on})}\$ has a Positive Temperature Coefficient.",
                            topicTag = "BJT vs FET"
                        )
                    )
                )
            )
        )

        val formulas = listOf(
            FormulaEntry(
                "f1", PE4_COURSE_ID, "Unit 1", "Wire Stretching & Temperature",
                "R = \\rho \\frac{L}{A}\nR_2 = k^2 R_1 \\quad \\left(\\text{stretch } k\\right)\n\\frac{R_2}{R_1} = \\frac{T_0 + T_2}{T_0 + T_1}",
                "Constant volume diameter scaling: R2 = R1 / m^4. Annealed copper T0 = 234.5 C."
            ),
            FormulaEntry(
                "f2", PE4_COURSE_ID, "Unit 1", "Voltage, Current Dividers & Wye-Delta",
                "V_x = V_T \\cdot \\frac{R_x}{R_T}\nI_1 = I_T \\cdot \\frac{R_2}{R_1 + R_2}\nR_1 = \\frac{R_b R_c}{R_a + R_b + R_c}",
                "Current divider puts the opposite resistor on top. Balanced networks: R_Delta = 3 * R_Y."
            ),
            FormulaEntry(
                "f3", PE4_COURSE_ID, "Unit 1", "Thevenin & DC Maximum Power",
                "R_{\\text{th}} = \\frac{V_{oc}}{I_{sc}}\nP_{\\max} = \\frac{V_{\\text{th}}^2}{4 R_{\\text{th}}}",
                "Occurs when RL = Rth with 50% efficiency. Keep dependent sources ON when finding Rth."
            ),
            FormulaEntry(
                "f4", PE4_COURSE_ID, "Unit 1", "Universal First-Order Transients",
                "x(t) = x(\\infty) + \\left[x(0^+) - x(\\infty)\\right] e^{-t/\\tau}\n\\tau_{RC} = R_{\\text{th}} C\n\\tau_{RL} = \\frac{L}{R_{\\text{th}}}",
                "1 tau = 63.2% charged (36.8% left); 5 tau = 99.3% steady state. Energy: 0.5 C V^2 and 0.5 L I^2."
            ),
            FormulaEntry(
                "f5", PE4_COURSE_ID, "Unit 1", "Electrostatics & Magnetic Circuits",
                "C = \\frac{\\varepsilon_0 \\varepsilon_r A}{d}\n\\Phi = \\frac{N I}{\\mathcal{R}}, \\quad \\mathcal{R} = \\frac{l}{\\mu_0 \\mu_r A}\nL = \\frac{N^2}{\\mathcal{R}}, \\quad L_{\\text{ser}} = L_1 + L_2 \\pm 2k\\sqrt{L_1 L_2}",
                "eps0 = 8.854e-12 F/m, mu0 = 4*pi*1e-7 H/m. Remember 1 cm^2 = 10^-4 m^2."
            ),
            FormulaEntry(
                "f6", PE4_COURSE_ID, "Unit 2", "AC Power & PF Correction",
                "P = V_{\\text{rms}} I_{\\text{rms}} \\cos\\theta = \\frac{1}{2} V_m I_m \\cos\\theta\nQ_C = P\\left(\\tan\\theta_1 - \\tan\\theta_2\\right)\nC = \\frac{Q_C}{2\\pi f V_{\\text{rms}}^2}",
                "Inductive load = Lagging PF (+Q). Capacitive load = Leading PF (-Q)."
            ),
            FormulaEntry(
                "f7", PE4_COURSE_ID, "Unit 2", "Series & Parallel RLC Resonance",
                "f_r = \\frac{1}{2\\pi\\sqrt{L C}}\nQ_s = \\frac{1}{R}\\sqrt{\\frac{L}{C}}, \\quad Q_p = R\\sqrt{\\frac{C}{L}}\nBW = \\frac{f_r}{Q}, \\quad f_r = \\sqrt{f_1 f_2}",
                "Series hits Z_min = R at resonance; parallel hits Z_max = R at resonance."
            ),
            FormulaEntry(
                "f8", PE4_COURSE_ID, "Unit 2", "Balanced 3-Phase & Two-Wattmeter",
                "P_T = \\sqrt{3}\\, V_L I_L \\cos\\theta = 3 V_P I_P \\cos\\theta\nP_T = W_1 + W_2\n\\tan\\theta = \\sqrt{3}\\,\\frac{W_1 - W_2}{W_1 + W_2}",
                "Wye: VL = sqrt(3)*Vp, IL = Ip. Delta: VL = Vp, IL = sqrt(3)*Ip. At PF = 0.5, one meter reads 0."
            ),
            FormulaEntry(
                "f9", PE4_COURSE_ID, "Unit 2", "Transformers: Reflection & Efficiency",
                "a = \\frac{N_1}{N_2} = \\frac{V_1}{V_2} = \\frac{I_2}{I_1}, \\quad Z_1 = a^2 Z_2\n\\%\\text{VR} = \\frac{V_{\\text{NL}} - V_{\\text{FL}}}{V_{\\text{FL}}} \\times 100\\%\nx_{\\max} = \\sqrt{\\frac{P_{\\text{core}}}{P_{\\text{cu,fl}}}}",
                "EMF: E = 4.44 f N Phi_max. OC test (LV) gives Core loss; SC test (HV) gives Copper loss."
            ),
            FormulaEntry(
                "f10", PE4_COURSE_ID, "Unit 2", "DC Machines & Induction Motors",
                "E = \\frac{P \\Phi Z N}{60 a}\nN_s = \\frac{120 f}{P}, \\quad s = \\frac{N_s - N_r}{N_s}, \\quad f_r = s f\nP_{\\text{ag}} : P_{\\text{rcu}} : P_{\\text{mech}} = 1 : s : (1 - s)",
                "Lap winding a = P; Wave winding a = 2. DC Gen: Eg = Vt + Ia*Ra. DC Motor: Eb = Vt - Ia*Ra."
            ),
            FormulaEntry(
                "f11", PE4_COURSE_ID, "Unit 3", "Semiconductors & Diode Resistance",
                "n \\cdot p = n_i^2\nI_D = I_S\\left(e^{\\frac{V_D}{\\eta V_T}} - 1\\right)\nr_d = \\frac{26\\text{ mV}}{I_D}",
                "Si at 300 K: ni = 1.5e10 cm^-3, Vk = 0.7 V (drops ~2 mV/C). Leakage Is doubles every +10 C."
            ),
            FormulaEntry(
                "f12", PE4_COURSE_ID, "Unit 3", "Rectifiers & Capacitor Input Filter",
                "V_{\\text{dc (HWR)}} = \\frac{V_p}{\\pi}, \\quad V_{\\text{dc (FWR)}} = \\frac{2 V_p}{\\pi}\nV_{r(pp)} = \\frac{V_p}{f_r R_L C}\nV_{\\text{dc (filt)}} = V_p - \\frac{V_{r(pp)}}{2}, \\quad V_{r(\\text{rms})} = \\frac{V_{r(pp)}}{2\\sqrt{3}}",
                "Bridge drops 1.4 V (two Si diodes). Full-wave ripple frequency fr = 2 * f_in (120 Hz at 60 Hz)."
            ),
            FormulaEntry(
                "f13", PE4_COURSE_ID, "Unit 3", "Zener Voltage Regulator",
                "V_{L(\\text{open})} = V_{\\text{in}} \\cdot \\frac{R_L}{R_S + R_L} \\ge V_Z\nI_Z = \\frac{V_{\\text{in}} - V_Z}{R_S} - \\frac{V_Z}{R_L}\nR_{L(\\min)} = \\frac{R_S V_Z}{V_{\\text{in}} - V_Z}",
                "Always check Step 0 (VL_open >= Vz) first. Worst-case heating occurs at max Vin and no load."
            ),
            FormulaEntry(
                "f14", PE4_COURSE_ID, "Unit 4", "BJT Gains & Bias Topologies",
                "\\alpha = \\frac{\\beta}{\\beta + 1}, \\quad \\beta = \\frac{\\alpha}{1 - \\alpha}\nI_B = \\frac{V_{\\text{th}} - 0.7}{R_{\\text{th}} + (\\beta + 1) R_E}\nI_{C(\\text{sat})} = \\frac{V_{CC} - 0.2}{R_C + R_E}",
                "VDB shortcut holds when beta*RE >= 10*R2. Area: C > E > B. Doping: E > C > B."
            ),
            FormulaEntry(
                "f15", PE4_COURSE_ID, "Unit 4", "JFET & MOSFET Transfer Equations",
                "I_D = I_{DSS}\\left(1 - \\frac{V_{GS}}{V_P}\\right)^2\ng_{m0} = \\frac{2 I_{DSS}}{|V_P|}, \\quad g_m = g_{m0}\\left(1 - \\frac{V_{GS}}{V_P}\\right)\nI_D = k\\left(V_{GS} - V_{GS(\\text{th})}\\right)^2",
                "Always IG = 0 A (gate resistor drops 0 V). Reject extraneous quadratic roots outside valid VGS."
            )
        )

        val traps = listOf(
            TrapEntry("t1", PE4_COURSE_ID, "Current Divider Numerator", "Putting R1 on top for I1.", "Always put the opposite resistor on top: I1 = It * R2 / (R1 + R2)."),
            TrapEntry("t2", PE4_COURSE_ID, "Superposition Power", "Adding P1 + P2 from separate source passes.", "Sum linear voltages or currents FIRST, then square for power."),
            TrapEntry("t3", PE4_COURSE_ID, "Area Conversion Trap", "Multiplying cm^2 by 10^-2 instead of 10^-4.", "1 cm^2 = 1e-4 m^2 and 1 mm^2 = 1e-6 m^2."),
            TrapEntry("t4", PE4_COURSE_ID, "Peak vs RMS in AC Power", "Using Vm * Im * cos(theta) without 0.5.", "Divide peak amplitudes by sqrt(2), or multiply by 0.5."),
            TrapEntry("t5", PE4_COURSE_ID, "Transformer Reflection", "Multiplying Z2 by turns ratio a instead of a^2.", "Always square the turns ratio: Z1 = a^2 * Z2."),
            TrapEntry("t6", PE4_COURSE_ID, "Bridge Silicon Drop", "Subtracting only 0.7 V in a bridge rectifier.", "Two Silicon diodes conduct every half cycle, so subtract 1.4 V."),
            TrapEntry("t7", PE4_COURSE_ID, "Center-Tapped PIV", "Using Vm instead of 2 * Vm_half.", "Center-tapped PIV is twice Bridge PIV (2 * Vm_half vs Vm)."),
            TrapEntry("t8", PE4_COURSE_ID, "Skipping Zener Step 0", "Assuming Vout = Vz and getting negative IZ.", "Check VL_open = Vin * RL / (Rs + RL) >= Vz before assuming Zener is ON."),
            TrapEntry("t9", PE4_COURSE_ID, "Negative NPN VCE", "Accepting negative VCE from active math.", "Negative VCE proves SATURATION (VCE ~ 0.2 V, IC = IC_sat)."),
            TrapEntry("t10", PE4_COURSE_ID, "Extraneous FET Quadratic Root", "Keeping a root where |VGS| > |VP| or VGS < Vth.", "JFET valid root must have 0 < ID < IDSS and |VGS| < |VP|.")
        )

        return ReviewCourse(
            id = PE4_COURSE_ID,
            title = "PE 4: Electronics (Prelims) + Padayon",
            subtitle = "4 Units | 16 Lessons | DC, AC, Machines, Diodes, BJT & FET",
            sourceLabel = "Built-in TUPV PE 4 + Padayon Compendium",
            builtIn = true,
            units = listOf(u1, u2, u3, u4),
            formulas = formulas,
            traps = traps
        )
    }
}
