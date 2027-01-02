package io.maru.nanamireview

/**
 * Built-in starter curriculum combining PE 4: Electronics (Prelims) + ELEX Project Padayon highlights.
 * Every numerical answer is pre-verified so Senpai gets zero wrong keys on day one.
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
                            prompt = "A cylindrical copper wire with R = 8 ohm is stretched uniformly to 2.5x its original length at constant volume. What is its new resistance?",
                            options = listOf("20 ohm", "40 ohm", "50 ohm", "64 ohm"),
                            correctIndex = 2,
                            explanation = "Constant volume stretch scales length by k and shrinks area by 1/k, so R_new = k^2 * R = (2.5)^2 * 8 = 50 ohm.",
                            mentalModel = "Pulling clay thinner makes the path longer AND narrower at the same time, giving a squared effect on resistance.",
                            formulaHint = "R2 = k^2 * R1",
                            topicTag = "Wire Stretching"
                        ),
                        ExerciseItem(
                            id = "u1_e2",
                            type = ExerciseType.FILL_IN,
                            prompt = "A 15 A current enters a parallel pair of 10 ohm and 5 ohm resistors. How many Amperes flow through the 10 ohm resistor?",
                            acceptedAnswers = listOf("5", "5.0", "5A", "5.0A"),
                            unitHint = "Amperes (A)",
                            explanation = "Current divider puts the OPPOSITE resistor in the numerator: I_10 = 15 * 5 / (10 + 5) = 5.0 A.",
                            mentalModel = "Current takes the path of least resistance: the 10 ohm branch is twice as hard to pass, so it only gets one third of 15 A.",
                            formulaHint = "I1 = It * R2 / (R1 + R2)",
                            topicTag = "Current Divider"
                        ),
                        ExerciseItem(
                            id = "u1_e3",
                            type = ExerciseType.MCQ,
                            prompt = "An annealed copper coil (T0 = 234.5 C) measures 40 ohm at 20 C. What is its resistance at 80 C?",
                            options = listOf("44.80 ohm", "49.43 ohm", "52.10 ohm", "56.25 ohm"),
                            correctIndex = 1,
                            explanation = "R2 = 40 * (234.5 + 80) / (234.5 + 20) = 40 * (314.5 / 254.5) = 49.43 ohm.",
                            mentalModel = "Metals have a Positive Temperature Coefficient (PTC): hotter atoms vibrate harder and scatter electrons more.",
                            formulaHint = "R2 / R1 = (T0 + T2) / (T0 + T1)",
                            topicTag = "Temp Coefficient"
                        ),
                        ExerciseItem(
                            id = "u1_e4",
                            type = ExerciseType.FLASHCARD,
                            prompt = "From Padayon Sheet 2: What is the 4-band resistor color code order from 0 to 9, and tolerance for Gold vs Silver?",
                            backAnswer = "0 Black, 1 Brown, 2 Red, 3 Orange, 4 Yellow, 5 Green, 6 Blue, 7 Violet, 8 Gray, 9 White. Gold = +/-5%, Silver = +/-10%, No band = +/-20%.",
                            explanation = "First two bands = significant digits, 3rd = multiplier (10^n), 4th = tolerance.",
                            mentalModel = "BBROYGBVGW: Big Boys Race Our Young Girls But Violet Generally Wins.",
                            topicTag = "Resistor Color Code"
                        )
                    )
                ),
                ReviewLesson(
                    id = "u1_l2_theorems",
                    unitId = "u1_dc_em",
                    title = "Network Theorems",
                    subtitle = "Thevenin, Norton, Wye Delta, Max Power, Millman",
                    order = 2,
                    exercises = listOf(
                        ExerciseItem(
                            id = "u1_e5",
                            type = ExerciseType.MCQ,
                            prompt = "A 30 V source feeds R1 = 12 ohm to Node A. R2 = 6 ohm goes from A to GND, and R3 = 6 ohm goes from A to terminal a. Find P_max deliverable to a load across a-b.",
                            options = listOf("1.50 W", "2.50 W", "5.00 W", "10.00 W"),
                            correctIndex = 1,
                            explanation = "Vth = 30 * 6/(12+6) = 10 V. Rth = (12 || 6) + 6 = 4 + 6 = 10 ohm. Pmax = Vth^2 / (4*Rth) = 100 / 40 = 2.50 W.",
                            mentalModel = "Thevenin wraps an entire messy network behind one clean API: one voltage source + one internal resistor.",
                            formulaHint = "Pmax = Vth^2 / (4 * Rth)",
                            topicTag = "Thevenin & Max Power"
                        ),
                        ExerciseItem(
                            id = "u1_e6",
                            type = ExerciseType.FILL_IN,
                            prompt = "Three equal 12 ohm resistors are wired in balanced Wye (Y). What is the resistance of each branch in the equivalent Delta?",
                            acceptedAnswers = listOf("36", "36 ohm", "36ohm"),
                            unitHint = "Ohms",
                            explanation = "Balanced Y to Delta multiplies by 3: R_delta = 3 * 12 = 36 ohm.",
                            mentalModel = "Delta resistors look bigger individually because current has parallel paths around the triangle.",
                            formulaHint = "R_delta = 3 * R_y",
                            topicTag = "Wye Delta"
                        ),
                        ExerciseItem(
                            id = "u1_e7",
                            type = ExerciseType.TRAP_SPOTTER,
                            prompt = "Board Claim: When solving a 2-source DC circuit by Superposition, compute P1 from Source 1 and P2 from Source 2, then add P_total = P1 + P2.",
                            isTrapStatement = true,
                            trapFix = "TRAP! Power is nonlinear (I^2*R). Sum the linear currents or voltages from each pass FIRST, then compute total power.",
                            explanation = "Superposition applies ONLY to linear quantities (voltage and current), never directly to power.",
                            mentalModel = "(I1 + I2)^2 != I1^2 + I2^2 because you drop the cross term 2*I1*I2.",
                            topicTag = "Superposition"
                        ),
                        ExerciseItem(
                            id = "u1_e8",
                            type = ExerciseType.MCQ,
                            prompt = "What is the power transfer efficiency of any DC circuit operating at Maximum Power Transfer (RL = Rth)?",
                            options = listOf("25%", "50%", "75%", "100%"),
                            correctIndex = 1,
                            explanation = "When RL = Rth, identical current flows through two equal resistances, so half the power heats Rth and half reaches RL (50%).",
                            mentalModel = "Maximum power transfer prioritizes output watts, not battery efficiency.",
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
                            prompt = "An uncharged 50 uF capacitor in series with 20 kohm is connected across 24 V DC at t = 0. Find vC at t = 2 s.",
                            options = listOf("15.17 V", "18.42 V", "20.75 V", "22.80 V"),
                            correctIndex = 2,
                            explanation = "tau = R*C = (20k)(50u) = 1.0 s. At t = 2*tau: vC = 24 * (1 - e^-2) = 24 * 0.8647 = 20.75 V.",
                            mentalModel = "An RC transient is an exponential easing tween from start state to target state; 2*tau reaches 86.5%.",
                            formulaHint = "x(t) = x(inf) + [x(0+) - x(inf)] * e^(-t/tau)",
                            topicTag = "RC Transients"
                        ),
                        ExerciseItem(
                            id = "u1_e10",
                            type = ExerciseType.FILL_IN,
                            prompt = "A 4 H inductor in series with 6 ohm connects to 36 V DC. How many Joules of energy are stored at steady state?",
                            acceptedAnswers = listOf("72", "72J", "72 J"),
                            unitHint = "Joules (J)",
                            explanation = "At DC steady state, an ideal inductor is a short circuit: I = 36 / 6 = 6 A. W = 0.5 * L * I^2 = 0.5 * 4 * 36 = 72 J.",
                            mentalModel = "Inductors resist current changes; once steady state arrives, voltage across the coil drops to zero and full current flows.",
                            formulaHint = "WL = 0.5 * L * I^2",
                            topicTag = "Inductor Energy"
                        ),
                        ExerciseItem(
                            id = "u1_e11",
                            type = ExerciseType.MATCH_PAIRS,
                            prompt = "Match each transient/damping concept (Padayon Sheet 4) to its exact condition:",
                            pairs = listOf(
                                MatchPair("1 time constant (1 tau)", "63.2% charged / 36.8% left"),
                                MatchPair("5 time constants (5 tau)", "99.3% (DC steady state)"),
                                MatchPair("Series RLC Overdamped", "alpha > omega_0"),
                                MatchPair("Series RLC Underdamped", "alpha < omega_0 (oscillates)")
                            ),
                            explanation = "In 2nd-order RLC circuits, damping ratio compares neper frequency alpha against resonant frequency omega_0.",
                            mentalModel = "Critical damping (alpha = omega_0) is the fastest settle with zero overshoot.",
                            topicTag = "Transient Benchmarks"
                        ),
                        ExerciseItem(
                            id = "u1_e12",
                            type = ExerciseType.TRAP_SPOTTER,
                            prompt = "Board Claim: Two capacitors in series add directly just like resistors in series (Ceq = C1 + C2).",
                            isTrapStatement = true,
                            trapFix = "TRAP! Capacitors combine OPPOSITE to resistors: series capacitors use 1/Ceq = 1/C1 + 1/C2; parallel capacitors add directly.",
                            explanation = "Putting plates in series effectively widens dielectric separation d, which lowers total capacitance.",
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
                            prompt = "A parallel-plate capacitor has area 100 cm^2, separation 0.5 mm, and dielectric er = 5. Find C.",
                            options = listOf("88.54 pF", "442.70 pF", "885.40 pF", "1770.80 pF"),
                            correctIndex = 2,
                            explanation = "Convert units carefully: A = 100e-4 = 0.01 m^2, d = 0.5e-3 m. C = (8.854e-12 * 5 * 0.01) / 5e-4 = 885.40 pF.",
                            mentalModel = "Always convert cm^2 to m^2 by multiplying by 10^-4 (NOT 10^-2!).",
                            formulaHint = "C = eps0 * er * A / d",
                            topicTag = "Electrostatics"
                        ),
                        ExerciseItem(
                            id = "u1_e14",
                            type = ExerciseType.FILL_IN,
                            prompt = "Two coils L1 = 16 mH and L2 = 25 mH are connected in SERIES AIDING with k = 0.5. Find equivalent inductance in mH.",
                            acceptedAnswers = listOf("61", "61mH", "61 mH"),
                            unitHint = "mH",
                            explanation = "M = 0.5 * sqrt(16 * 25) = 0.5 * 20 = 10 mH. Series aiding: Leq = 16 + 25 + 2(10) = 61 mH.",
                            mentalModel = "Series aiding means both coils push magnetic flux in the same direction, adding +2M.",
                            formulaHint = "Leq = L1 + L2 + 2M, M = k*sqrt(L1*L2)",
                            topicTag = "Coupled Inductors"
                        ),
                        ExerciseItem(
                            id = "u1_e15",
                            type = ExerciseType.MCQ,
                            prompt = "A 400-turn coil carrying 1.5 A is wound on a core with reluctance 3 x 10^5 At/Wb. Find the magnetic flux.",
                            options = listOf("0.5 mWb", "1.0 mWb", "2.0 mWb", "4.0 mWb"),
                            correctIndex = 2,
                            explanation = "MMF = N*I = 400 * 1.5 = 600 At. Flux phi = MMF / Rel = 600 / 3e5 = 2.0 mWb.",
                            mentalModel = "Magnetic circuits obey Ohm's Law: Flux = MMF / Reluctance (just like I = V / R).",
                            formulaHint = "phi = (N * I) / Rel",
                            topicTag = "Magnetic Circuits"
                        ),
                        ExerciseItem(
                            id = "u1_e16",
                            type = ExerciseType.MATCH_PAIRS,
                            prompt = "Match each Electric Circuit quantity to its exact Magnetic Circuit analog:",
                            pairs = listOf(
                                MatchPair("Voltage (V)", "MMF (N*I, At)"),
                                MatchPair("Current (I)", "Magnetic Flux (Wb)"),
                                MatchPair("Resistance (R)", "Reluctance (At/Wb)"),
                                MatchPair("Conductance (G)", "Permeance (Wb/At)")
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
                            prompt = "An AC load has v(t) = 170 sin(377t) V and i(t) = 10 sin(377t - 60 deg) A. What is the real power consumed?",
                            options = listOf("425 W", "736 W", "850 W", "1700 W"),
                            correctIndex = 0,
                            explanation = "Since 170 and 10 are PEAK amplitudes, divide by 2: P = 0.5 * 170 * 10 * cos(60 deg) = 425 W.",
                            mentalModel = "Time-domain sinusoids give PEAK values, never RMS. Always divide each by sqrt(2) (so product divides by 2)!",
                            formulaHint = "P = 0.5 * Vm * Im * cos(theta)",
                            topicTag = "AC Power"
                        ),
                        ExerciseItem(
                            id = "u2_e2",
                            type = ExerciseType.FILL_IN,
                            prompt = "A 12 kW inductive load runs at 0.60 lagging PF. How many kVAR of parallel capacitance brings PF up to 0.80 lagging?",
                            acceptedAnswers = listOf("7", "7.0", "7.00", "7 kVAR", "7kVAR"),
                            unitHint = "kVAR",
                            explanation = "tan(acos 0.6) = 4/3, tan(acos 0.8) = 3/4. Qc = 12 * (4/3 - 3/4) = 12 * (7/12) = 7.00 kVAR.",
                            mentalModel = "Capacitors supply leading reactive power locally so the utility line carries less wasted current.",
                            formulaHint = "Qc = P * (tan(th1) - tan(th2))",
                            topicTag = "PF Correction"
                        ),
                        ExerciseItem(
                            id = "u2_e3",
                            type = ExerciseType.MATCH_PAIRS,
                            prompt = "Match each waveform (Padayon Sheet 5) to its exact RMS value (for peak Vm):",
                            pairs = listOf(
                                MatchPair("Full-Wave Sine", "Vm / sqrt(2) = 0.707 Vm"),
                                MatchPair("Half-Wave Sine", "Vm / 2 = 0.500 Vm"),
                                MatchPair("Triangular / Sawtooth", "Vm / sqrt(3) = 0.577 Vm"),
                                MatchPair("Symmetric Square Wave", "Vm (Form Factor = 1.0)")
                            ),
                            explanation = "These four RMS formulas cover 95% of PRC AC waveform questions.",
                            topicTag = "Waveforms Table"
                        ),
                        ExerciseItem(
                            id = "u2_e4",
                            type = ExerciseType.TRAP_SPOTTER,
                            prompt = "Board Claim: For an AC source with Zth = 4 + j3 ohm, an unconstrained complex load gets maximum power when ZL = 4 + j3 ohm.",
                            isTrapStatement = true,
                            trapFix = "TRAP! AC Max Power Transfer requires the COMPLEX CONJUGATE: ZL = 4 - j3 ohm so the reactances cancel out to zero!",
                            explanation = "Canceling +j3 with -j3 puts the circuit in resonance, leaving purely resistive transfer.",
                            formulaHint = "ZL = Zth* = Rth - jXth",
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
                            prompt = "A series RLC circuit has R = 5 ohm, L = 25 mH, and C = 10 uF. Find fr, Q, and BW.",
                            options = listOf("318.3 Hz, Q=10, BW=31.83 Hz", "318.3 Hz, Q=5, BW=63.66 Hz", "636.6 Hz, Q=10, BW=63.66 Hz", "159.2 Hz, Q=20, BW=7.96 Hz"),
                            correctIndex = 0,
                            explanation = "fr = 1/(2*pi*sqrt(25e-3*10e-6)) = 318.31 Hz; Q = (1/5)*sqrt(25e-3/10e-6) = 10; BW = fr/Q = 31.83 Hz.",
                            mentalModel = "Higher Q means a sharper audio EQ spike and narrower bandwidth.",
                            formulaHint = "fr = 1/(2*pi*sqrt(LC)), Qs = (1/R)*sqrt(L/C), BW = fr/Q",
                            topicTag = "Series Resonance"
                        ),
                        ExerciseItem(
                            id = "u2_e6",
                            type = ExerciseType.FILL_IN,
                            prompt = "A balanced Wye 3-phase load has V_phase = 120 Vrms and draws 12 A per phase at 0.80 lagging PF. Find total 3-phase power in Watts.",
                            acceptedAnswers = listOf("3456", "3456W", "3456 W"),
                            unitHint = "Watts (W)",
                            explanation = "PT = 3 * Vp * Ip * cos(theta) = 3 * 120 * 12 * 0.8 = 3456 W.",
                            mentalModel = "Balanced 3-phase power is simply 3 times the power of one single phase!",
                            formulaHint = "PT = 3 * Vp * Ip * PF = sqrt(3) * VL * IL * PF",
                            topicTag = "Three-Phase Power"
                        ),
                        ExerciseItem(
                            id = "u2_e7",
                            type = ExerciseType.MCQ,
                            prompt = "In a two-wattmeter test of a balanced 3-phase inductive load, W1 = 2000 W and W2 = 0 W. What is the load power factor?",
                            options = listOf("0.00", "0.50", "0.707", "0.866"),
                            correctIndex = 1,
                            explanation = "tan(theta) = sqrt(3)*(2000 - 0)/(2000 + 0) = sqrt(3) => theta = 60 deg => PF = cos(60 deg) = 0.50.",
                            mentalModel = "Memorize the 3 landmarks: PF = 1 (W1=W2), PF = 0.5 (one reads 0), PF < 0.5 (one reads negative).",
                            formulaHint = "tan(theta) = sqrt(3) * (W1 - W2)/(W1 + W2)",
                            topicTag = "Two-Wattmeter"
                        ),
                        ExerciseItem(
                            id = "u2_e8",
                            type = ExerciseType.FLASHCARD,
                            prompt = "State Blondel's Theorem (Padayon Sheet 7) for K-wire polyphase power measurement.",
                            backAnswer = "The total power supplied by a K-wire AC system can always be measured accurately by (K - 1) wattmeters (e.g., 2 wattmeters for a 3-wire system).",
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
                            prompt = "An ideal transformer has 2000 primary turns and 200 secondary turns. A 15 ohm secondary load reflects as how many ohms on the primary?",
                            acceptedAnswers = listOf("1500", "1500 ohm", "1.5k", "1.5 kohm"),
                            unitHint = "Ohms",
                            explanation = "a = N1/N2 = 2000/200 = 10. Reflected impedance scales by a^2: Z1 = 10^2 * 15 = 1500 ohm.",
                            mentalModel = "Voltage steps up by a while current steps down by a, so V/I (impedance) scales by a^2!",
                            formulaHint = "Z1 = (N1 / N2)^2 * Z2",
                            topicTag = "Impedance Reflection"
                        ),
                        ExerciseItem(
                            id = "u2_e10",
                            type = ExerciseType.MCQ,
                            prompt = "A transformer has V_NL = 240 V and V_FL = 230 V. What is its percent voltage regulation?",
                            options = listOf("4.17%", "4.35%", "4.55%", "5.00%"),
                            correctIndex = 1,
                            explanation = "%VR = (V_NL - V_FL) / V_FL * 100% = (240 - 230) / 230 * 100% = 4.35%.",
                            mentalModel = "Always divide by FULL-LOAD voltage, never no-load voltage!",
                            formulaHint = "%VR = (V_NL - V_FL) / V_FL * 100%",
                            topicTag = "Voltage Regulation"
                        ),
                        ExerciseItem(
                            id = "u2_e11",
                            type = ExerciseType.MCQ,
                            prompt = "A transformer has core loss Pcore = 200 W and full-load copper loss Pcu_fl = 800 W. At what % of full load does maximum efficiency occur?",
                            options = listOf("25%", "50%", "70.7%", "100%"),
                            correctIndex = 1,
                            explanation = "Max efficiency occurs when variable copper loss equals constant core loss: x = sqrt(200 / 800) = 0.50 (50% load).",
                            mentalModel = "Core loss stays flat while copper loss climbs as x^2; efficiency peaks right where the two lines cross.",
                            formulaHint = "x_max = sqrt(Pcore / Pcu_fl)",
                            topicTag = "Transformer Efficiency"
                        ),
                        ExerciseItem(
                            id = "u2_e12",
                            type = ExerciseType.MATCH_PAIRS,
                            prompt = "Match each Transformer test/formula to what it determines:",
                            pairs = listOf(
                                MatchPair("Open-Circuit Test (LV side)", "Core / Iron loss (constant)"),
                                MatchPair("Short-Circuit Test (HV side)", "Full-load Copper loss (x^2)"),
                                MatchPair("EMF Equation", "E = 4.44 * f * N * Phi_max"),
                                MatchPair("Leading PF Load", "Can cause negative %VR")
                            ),
                            explanation = "OC test runs at rated voltage (no current); SC test runs at rated current (tiny voltage).",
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
                            prompt = "A 4-pole, 60 Hz 3-phase induction motor rotates at 1710 rpm. Find its slip s and rotor frequency fr.",
                            options = listOf("2.5%, 1.5 Hz", "4.0%, 2.4 Hz", "5.0%, 3.0 Hz", "6.0%, 3.6 Hz"),
                            correctIndex = 2,
                            explanation = "Ns = 120*60/4 = 1800 rpm. s = (1800 - 1710)/1800 = 0.05 (5.0%). fr = s*f = 0.05*60 = 3.0 Hz.",
                            mentalModel = "Slip measures how far behind the rotating stator magnetic field the rotor lags; without slip, zero rotor current is induced!",
                            formulaHint = "Ns = 120f/P, s = (Ns - Nr)/Ns, fr = s*f",
                            topicTag = "Induction Motors"
                        ),
                        ExerciseItem(
                            id = "u2_e14",
                            type = ExerciseType.FILL_IN,
                            prompt = "A DC shunt generator delivers 48 A at Vt = 240 V. Rsh = 120 ohm and Ra = 0.2 ohm. Find generated EMF Eg in Volts.",
                            acceptedAnswers = listOf("250", "250.0", "250V", "250 V"),
                            unitHint = "Volts (V)",
                            explanation = "Ish = 240/120 = 2 A; Ia = IL + Ish = 48 + 2 = 50 A; Eg = Vt + Ia*Ra = 240 + 50(0.2) = 250.0 V.",
                            mentalModel = "In a generator, internal Eg must be HIGHER than terminal Vt to overcome the Ia*Ra drop inside the armature.",
                            formulaHint = "Eg = Vt + Ia * Ra",
                            topicTag = "DC Generators"
                        ),
                        ExerciseItem(
                            id = "u2_e15",
                            type = ExerciseType.TRAP_SPOTTER,
                            prompt = "Board Claim: It is completely safe to start and run a DC Series Motor with zero mechanical load attached to its shaft.",
                            isTrapStatement = true,
                            trapFix = "TRAP! At no load, Ia -> 0 so field flux Phi -> 0. Since speed N is proportional to 1/Phi, a DC Series Motor runs away to destructive overspeed!",
                            explanation = "Always couple a DC series motor rigidly to a load (never a belt that can slip off).",
                            topicTag = "DC Series Motor"
                        ),
                        ExerciseItem(
                            id = "u2_e16",
                            type = ExerciseType.MCQ,
                            prompt = "In a DC machine armature EMF equation E = (P*Phi*Z*N)/(60*a), what is 'a' for a 6-pole Wave-wound armature?",
                            options = listOf("1", "2", "3", "6"),
                            correctIndex = 1,
                            explanation = "Wave winding ALWAYS has a = 2 parallel paths regardless of pole count (Lap winding has a = P).",
                            mentalModel = "Memory hook: Lap = Poles (a = P), Wave = 2 (high voltage, low current).",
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
                            prompt = "Silicon at 300 K (ni = 1.5e10 cm^-3) is doped with NA = 3e15 cm^-3 acceptors. Find minority electron concentration n.",
                            options = listOf("5.0e4 cm^-3", "7.5e4 cm^-3", "2.25e5 cm^-3", "3.0e15 cm^-3"),
                            correctIndex = 1,
                            explanation = "By Mass-Action Law n*p = ni^2: n = (1.5e10)^2 / (3e15) = 2.25e20 / 3e15 = 7.5e4 cm^-3.",
                            mentalModel = "Adding lots of holes makes electrons recombine faster, pushing minority density down so n*p stays locked at ni^2.",
                            formulaHint = "n * p = ni^2",
                            topicTag = "Mass Action Law"
                        ),
                        ExerciseItem(
                            id = "u3_e2",
                            type = ExerciseType.FILL_IN,
                            prompt = "Find the AC dynamic resistance rd (in ohms) of a Silicon diode conducting 5 mA DC at 300 K (VT = 26 mV).",
                            acceptedAnswers = listOf("5.2", "5.2 ohm", "5.2ohm"),
                            unitHint = "Ohms",
                            explanation = "rd = VT / ID = 26 mV / 5 mA = 5.2 ohm.",
                            mentalModel = "Higher forward DC current pushes you onto a steeper part of the exponential curve, lowering AC resistance.",
                            formulaHint = "rd = 26 mV / ID",
                            topicTag = "Diode Dynamic Resistance"
                        ),
                        ExerciseItem(
                            id = "u3_e3",
                            type = ExerciseType.MATCH_PAIRS,
                            prompt = "Match each semiconductor concept to its exact value or rule:",
                            pairs = listOf(
                                MatchPair("Silicon Band Gap & Vk", "1.1 eV, 0.7 V"),
                                MatchPair("Germanium Band Gap & Vk", "0.67 eV, 0.3 V"),
                                MatchPair("N-type Donors (Group V)", "P, As, Sb (Pentavalent)"),
                                MatchPair("Reverse Leakage Is Temp Rule", "Doubles every +10 C")
                            ),
                            explanation = "Also remember Vk drops by ~2 mV per degree C rise.",
                            topicTag = "Semiconductor Facts"
                        ),
                        ExerciseItem(
                            id = "u3_e4",
                            type = ExerciseType.MCQ,
                            prompt = "Which breakdown mechanism dominates in Zener diodes rated BELOW 5 V, and what is its temperature coefficient?",
                            options = listOf("Avalanche, Positive TC", "Avalanche, Negative TC", "Zener tunneling, Negative TC", "Zener tunneling, Positive TC"),
                            correctIndex = 2,
                            explanation = "Below 5 V, narrow heavily doped junctions break down via quantum tunneling (Zener effect) with a Negative Temperature Coefficient (NTC).",
                            mentalModel = "Around 5.1 V to 5.6 V, Zener (NTC) and Avalanche (PTC) cancel out for rock-solid voltage references.",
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
                            prompt = "An unfiltered Silicon Full-Wave Bridge Rectifier is fed by a 20 Vrms secondary. Accounting for 0.7 V diode drops, find Vdc.",
                            options = listOf("12.73 V", "17.12 V", "17.56 V", "18.01 V"),
                            correctIndex = 1,
                            explanation = "Vp_sec = 20*sqrt(2) = 28.28 V. Subtract TWO drops (1.4 V): Vp_out = 26.88 V. Vdc = 2*26.88/pi = 17.12 V.",
                            mentalModel = "Bridge puts TWO diodes in series with the load every half cycle, costing 1.4 V instead of 0.7 V.",
                            formulaHint = "Vp_out = Vm - 1.4 V, Vdc = 2*Vp_out / pi",
                            topicTag = "Bridge Rectifier"
                        ),
                        ExerciseItem(
                            id = "u3_e6",
                            type = ExerciseType.FILL_IN,
                            prompt = "A 60 Hz full-wave rectifier has Vp_out = 20 V across RL = 2 kohm filtered by C = 250 uF. Find filtered Vdc in Volts.",
                            acceptedAnswers = listOf("19.83", "19.8", "19.83V", "19.83 V"),
                            unitHint = "Volts (V)",
                            explanation = "Full-wave ripple frequency fr = 120 Hz! Vr(pp) = 20 / (120 * 2000 * 250e-6) = 0.333 V. Vdc = 20 - 0.333/2 = 19.83 V.",
                            mentalModel = "The filter capacitor charges at every peak (120 times per second for FW) and gently sags between peaks.",
                            formulaHint = "Vr(pp) = Vp / (fr * RL * C), Vdc = Vp - Vr(pp)/2",
                            topicTag = "Capacitor Filter"
                        ),
                        ExerciseItem(
                            id = "u3_e7",
                            type = ExerciseType.TRAP_SPOTTER,
                            prompt = "Board Claim: For the same DC output voltage, a Center-Tapped FWR requires HALF the diode PIV rating of a Bridge FWR.",
                            isTrapStatement = true,
                            trapFix = "TRAP! It is the exact opposite: Center-Tapped PIV = 2*Vm_half, which is TWICE the Bridge PIV (= Vm)!",
                            explanation = "During reverse bias in a center-tapped rectifier, the OFF diode sees the full secondary end-to-end voltage.",
                            topicTag = "Rectifier PIV"
                        ),
                        ExerciseItem(
                            id = "u3_e8",
                            type = ExerciseType.MATCH_PAIRS,
                            prompt = "Match each rectifier spec to its exact ideal value:",
                            pairs = listOf(
                                MatchPair("HWR Max Efficiency & Ripple", "40.6%, r = 1.21"),
                                MatchPair("FWR Max Efficiency & Ripple", "81.2%, r = 0.482"),
                                MatchPair("FWR Ripple Frequency (60 Hz in)", "120 Hz (2 * f_in)"),
                                MatchPair("Triangular Ripple RMS", "Vr(pp) / (2 * sqrt(3))")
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
                            prompt = "A 12 V peak (+12 V to -12 V) sine wave feeds an ideal NEGATIVE clamper. What are the output peaks?",
                            options = listOf("0 V and +24 V", "0 V and -24 V", "+12 V and 0 V", "-12 V and +12 V"),
                            correctIndex = 1,
                            explanation = "A negative clamper shifts the entire waveform down, clamping the top peak at 0 V while preserving the 24 Vpp swing down to -24 V.",
                            mentalModel = "Clippers chop amplitude; Clampers always have a series capacitor and slide the whole waveform vertically without changing Vpp!",
                            topicTag = "Clampers"
                        ),
                        ExerciseItem(
                            id = "u3_e10",
                            type = ExerciseType.MCQ,
                            prompt = "A 10 V peak sine wave feeds a POSITIVE clamper using a practical Silicon diode (0.7 V). What are the output peaks?",
                            options = listOf("0 V and +20 V", "-0.7 V and +19.3 V", "+0.7 V and +20.7 V", "-0.7 V and +10 V"),
                            correctIndex = 1,
                            explanation = "During the negative charging half cycle, the forward-biased Si diode clamps Vout to -0.7 V; preserving the 20 Vpp swing yields +19.3 V.",
                            mentalModel = "Sanity check: 19.3 - (-0.7) = 20.0 Vpp, matching the input swing!",
                            topicTag = "Practical Clamper"
                        ),
                        ExerciseItem(
                            id = "u3_e11",
                            type = ExerciseType.FLASHCARD,
                            prompt = "What is the 3-step speedrun method to solve ANY biased or unbiased Clamper circuit?",
                            backAnswer = "1) Start on the half cycle that turns the diode ON -> find Vout and capacitor charge VC by KVL. 2) Switch to the opposite peak (diode OFF) -> compute the other Vout peak using that exact VC. 3) Sanity check: output Vpp must equal input Vpp!",
                            explanation = "Always start on the diode-ON half cycle so you immediately lock in VC.",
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
                            prompt = "A Zener regulator has Vin = 12 V, Vz = 10 V, Rs = 1 kohm, RL = 2 kohm. Find Vout and IZ.",
                            options = listOf("10.0 V, 0 mA", "10.0 V, 2.0 mA", "8.0 V, 0 mA", "6.0 V, 1.0 mA"),
                            correctIndex = 2,
                            explanation = "Step 0 Check! Open-circuit divider gives VL = 12 * 2k/(1k+2k) = 8.0 V < Vz (10 V). The Zener stays OFF, so IZ = 0 mA and Vout = 8.0 V!",
                            mentalModel = "Never skip Step 0! A Zener spillway only opens if the water actually reaches Vz.",
                            formulaHint = "VL_open = Vin * RL / (Rs + RL) >= Vz ?",
                            topicTag = "Zener Step 0 Trap"
                        ),
                        ExerciseItem(
                            id = "u3_e13",
                            type = ExerciseType.FILL_IN,
                            prompt = "A Zener regulator has Vin = 24 V, Vz = 12 V, Rs = 300 ohm, RL = 600 ohm. Find Zener power dissipation PZ in mW.",
                            acceptedAnswers = listOf("240", "240mW", "240 mW", "0.24W", "0.24"),
                            unitHint = "mW",
                            explanation = "VL_open = 16 V > 12 V (ON). IS = (24-12)/300 = 40 mA; IL = 12/600 = 20 mA; IZ = 20 mA; PZ = 12 * 20 mA = 240 mW.",
                            formulaHint = "IZ = IS - IL, PZ = Vz * IZ",
                            topicTag = "Zener Power"
                        ),
                        ExerciseItem(
                            id = "u3_e14",
                            type = ExerciseType.MATCH_PAIRS,
                            prompt = "Match each Special Purpose Diode to its defining physics/application:",
                            pairs = listOf(
                                MatchPair("Schottky Diode", "Metal-N junction, ultra-fast switch, ~0.3 V drop"),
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
                    subtitle = "Alpha/beta/gamma, doping order, 4 operating modes",
                    order = 1,
                    exercises = listOf(
                        ExerciseItem(
                            id = "u4_e1",
                            type = ExerciseType.FILL_IN,
                            prompt = "A BJT has DC current gain beta = 199. Calculate its exact common-base current gain alpha.",
                            acceptedAnswers = listOf("0.995", ".995"),
                            unitHint = "Unitless (0 to 1)",
                            explanation = "alpha = beta / (beta + 1) = 199 / 200 = 0.995.",
                            mentalModel = "Alpha is always slightly below 1 because emitter current splits into 99.5% collector and 0.5% base.",
                            formulaHint = "alpha = beta / (beta + 1)",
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
                            prompt = "An NPN BJT switch (beta = 80, VCE_sat = 0.2 V) has VCC = 12 V and RC = 1.2 kohm. Find minimum IB for hard saturation.",
                            options = listOf("98.3 uA", "122.9 uA", "150.0 uA", "245.8 uA"),
                            correctIndex = 1,
                            explanation = "IC(sat) = (12 - 0.2) / 1.2k = 9.833 mA. IB(min) = 9.833 mA / 80 = 122.9 uA.",
                            mentalModel = "Check saturation FIRST before trusting IC = beta*IB; if IB exceeds IB(min), IC stops climbing at IC(sat).",
                            formulaHint = "IB(min) = IC(sat) / beta",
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
                            prompt = "An emitter-stabilized Si NPN circuit has VCC = 15 V, RB = 330 kohm, RC = 2 kohm, RE = 1 kohm, beta = 100. Find VCE.",
                            options = listOf("3.85 V", "5.01 V", "6.42 V", "8.36 V"),
                            correctIndex = 1,
                            explanation = "IB = (15 - 0.7)/(330k + 101k) = 33.18 uA; IC = 3.318 mA; IE = 3.351 mA; VCE = 15 - 3.318(2) - 3.351(1) = 5.01 V.",
                            formulaHint = "IB = (VCC - 0.7) / (RB + (beta+1)*RE)",
                            topicTag = "Emitter Bias"
                        ),
                        ExerciseItem(
                            id = "u4_e6",
                            type = ExerciseType.FILL_IN,
                            prompt = "A Si NPN voltage-divider circuit has VCC = 20 V, R1 = 40k, R2 = 10k, RC = 3k, RE = 1.5k, beta = 150. Find VCE (approx method).",
                            acceptedAnswers = listOf("10.1", "10.10", "10.1V", "10.10V"),
                            unitHint = "Volts (V)",
                            explanation = "Check: beta*RE = 225k >= 10*R2 (100k) -> valid! VB = 20*(10/50) = 4.0 V; VE = 3.3 V; IE = 3.3/1.5k = 2.20 mA; VCE = 20 - 2.2(4.5) = 10.10 V.",
                            mentalModel = "When beta*RE >= 10*R2, the base draws so little current that R1 and R2 behave like an unloaded voltage divider.",
                            formulaHint = "Check beta*RE >= 10*R2 -> VB, VE=VB-0.7, IE=VE/RE",
                            topicTag = "Voltage Divider Bias"
                        ),
                        ExerciseItem(
                            id = "u4_e7",
                            type = ExerciseType.MATCH_PAIRS,
                            prompt = "Match each BJT Stability Factor (Padayon Sheet 20) to its exact unit or definition:",
                            pairs = listOf(
                                MatchPair("S(ICO) = dIC / dICO", "Unitless (Fixed Bias = beta + 1)"),
                                MatchPair("S(VBE) = dIC / dVBE", "Siemens (A/V)"),
                                MatchPair("S(beta) = dIC / d(beta)", "Amperes (A)"),
                                MatchPair("Voltage Divider Bias", "Best thermal stability (S -> 1)")
                            ),
                            explanation = "Lower S means less Q-point drift with temperature!",
                            topicTag = "Stability Factors"
                        ),
                        ExerciseItem(
                            id = "u4_e8",
                            type = ExerciseType.TRAP_SPOTTER,
                            prompt = "Board Claim: If your active-region NPN math produces VCE = -2.4 V, that means the collector is simply 2.4 V below the emitter.",
                            isTrapStatement = true,
                            trapFix = "TRAP! A negative VCE from active NPN formulas is impossible with positive VCC. It proves the transistor is in SATURATION (VCE ~ 0.2 V, IC = IC_sat)!",
                            explanation = "Always clamp saturated circuits at VCE(sat) = 0.2 V.",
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
                            prompt = "An N-channel JFET with IDSS = 10 mA and VP = -5 V is fixed biased at VGS = -2 V. Find ID.",
                            options = listOf("1.60 mA", "3.60 mA", "4.00 mA", "6.00 mA"),
                            correctIndex = 1,
                            explanation = "Shockley: ID = 10 * (1 - (-2)/(-5))^2 = 10 * (0.6)^2 = 3.60 mA.",
                            mentalModel = "JFETs are voltage-controlled valves with IG = 0 A; more negative VGS pinches the channel narrower.",
                            formulaHint = "ID = IDSS * (1 - VGS/VP)^2",
                            topicTag = "Shockley Equation"
                        ),
                        ExerciseItem(
                            id = "u4_e10",
                            type = ExerciseType.FILL_IN,
                            prompt = "An N-channel JFET (IDSS = 16 mA, VP = -4 V) is self-biased with RS = 500 ohm. Find quiescent drain current ID in mA.",
                            acceptedAnswers = listOf("4", "4.0", "4.00", "4mA", "4 mA"),
                            unitHint = "mA",
                            explanation = "VGS = -0.5*ID => ID = 16*(1 - ID/8)^2 => ID^2 - 20*ID + 64 = 0 => (ID - 4)(ID - 16) = 0. Reject 16 mA (beyond VP), keep 4.00 mA!",
                            mentalModel = "Always reject the extraneous quadratic root that puts |VGS| > |VP| or ID > IDSS.",
                            formulaHint = "VGS = -ID * RS + Shockley",
                            topicTag = "JFET Self-Bias"
                        ),
                        ExerciseItem(
                            id = "u4_e11",
                            type = ExerciseType.MCQ,
                            prompt = "For that same JFET (IDSS = 16 mA, VP = -4 V) operating at VGS = -2 V, find its transconductance gm.",
                            options = listOf("2.00 mS", "4.00 mS", "6.00 mS", "8.00 mS"),
                            correctIndex = 1,
                            explanation = "gm0 = 2*IDSS/|VP| = 2*16/4 = 8.0 mS. gm = gm0*(1 - VGS/VP) = 8.0*(1 - 2/4) = 4.00 mS.",
                            formulaHint = "gm0 = 2*IDSS/|VP|, gm = gm0*(1 - VGS/VP)",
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
                            prompt = "An N-channel E-MOSFET has VGS(th) = 3 V and ID(on) = 8 mA at VGS(on) = 5 V. Find ID (in mA) when VGS = 6 V.",
                            acceptedAnswers = listOf("18", "18.0", "18mA", "18 mA"),
                            unitHint = "mA",
                            explanation = "k = 8 / (5 - 3)^2 = 2.0 mA/V^2. At VGS = 6 V: ID = 2.0 * (6 - 3)^2 = 18.0 mA.",
                            mentalModel = "E-MOSFETs are normally OFF (no IDSS!) and only start conducting once VGS exceeds threshold VGS(th).",
                            formulaHint = "ID = k * (VGS - Vth)^2",
                            topicTag = "E-MOSFET"
                        ),
                        ExerciseItem(
                            id = "u4_e13",
                            type = ExerciseType.MCQ,
                            prompt = "What is the drain current ID of a zero-biased D-MOSFET (VGS = 0 V)?",
                            options = listOf("0 mA", "0.5 * IDSS", "IDSS", "2 * IDSS"),
                            correctIndex = 2,
                            explanation = "A D-MOSFET has a built-in physical channel at VGS = 0 V, so Shockley gives ID = IDSS*(1 - 0)^2 = IDSS.",
                            topicTag = "D-MOSFET"
                        ),
                        ExerciseItem(
                            id = "u4_e14",
                            type = ExerciseType.MATCH_PAIRS,
                            prompt = "Match each transistor family to its defining board-exam trait:",
                            pairs = listOf(
                                MatchPair("BJT", "Current-controlled, bipolar, NTC thermal runaway risk"),
                                MatchPair("JFET", "Depletion-only, reverse PN gate, IG = 0"),
                                MatchPair("D-MOSFET", "Depletion & Enhancement modes, supports VGS = 0"),
                                MatchPair("E-MOSFET", "Normally OFF, VGS > Vth, PTC channel self-limiting")
                            ),
                            explanation = "MOSFETs resist thermal runaway because channel resistance RDS(on) has a Positive Temperature Coefficient.",
                            topicTag = "BJT vs FET"
                        )
                    )
                )
            )
        )

        val formulas = listOf(
            FormulaEntry("f1", PE4_COURSE_ID, "Unit 1", "Wire Stretching & Temp", "R2 = k^2 * R1 (const vol)  |  R2 = R1 / m^4 (diameter)\nR2 / R1 = (T0 + T2) / (T0 + T1)  [Cu T0 = 234.5 C]", "Metals = PTC; Semiconductors & Carbon = NTC."),
            FormulaEntry("f2", PE4_COURSE_ID, "Unit 1", "Dividers & Wye-Delta", "Vx = Vt * Rx / Rt  |  I1 = It * R2 / (R1 + R2)\nBalanced: R_delta = 3 * R_y\nDelta->Y: R1 = (Rb*Rc)/(Ra+Rb+Rc)", "Current divider ALWAYS puts opposite resistor on top."),
            FormulaEntry("f3", PE4_COURSE_ID, "Unit 1", "Thevenin & DC Max Power", "Vth = Voc, Rth = Voc / Isc\nMax Power (RL = Rth): Pmax = Vth^2 / (4 * Rth), Eff = 50%", "Keep dependent sources ON when finding Rth."),
            FormulaEntry("f4", PE4_COURSE_ID, "Unit 1", "Universal Transients", "x(t) = x(inf) + [x(0+) - x(inf)] * e^(-t / tau)\nRC: tau = Rth * C  |  RL: tau = L / Rth\n1 tau = 63.2% / 36.8%  |  5 tau = 99.3%", "Wc = 0.5*C*V^2; WL = 0.5*L*I^2."),
            FormulaEntry("f5", PE4_COURSE_ID, "Unit 1", "Electrostatics & Magnetics", "C = eps0 * er * A / d  (eps0 = 8.854e-12 F/m)\nMMF = N*I, Rel = l/(mu0*ur*A), phi = MMF/Rel\nL = N^2 / Rel, M = k*sqrt(L1*L2), Lser = L1 + L2 +/- 2M", "mu0 = 4*pi*1e-7 H/m. 1 cm^2 = 1e-4 m^2."),
            FormulaEntry("f6", PE4_COURSE_ID, "Unit 2", "AC Power & PF Correction", "S = Vrms * Irms* = P + jQ  |  P = 0.5*Vm*Im*cos(th)\nPF = cos(th) = P/S = R/|Z|\nQc = P*(tan(th1) - tan(th2)), C = Qc / (2*pi*f*Vrms^2)", "Lagging = inductive (+Q); Leading = capacitive (-Q)."),
            FormulaEntry("f7", PE4_COURSE_ID, "Unit 2", "Series & Parallel Resonance", "fr = 1 / (2*pi*sqrt(L*C)), BW = fr / Q, fr = sqrt(f1*f2)\nSeries: Qs = wL/R = (1/R)*sqrt(L/C)\nParallel: Qp = R/wL = R*sqrt(C/L)", "Series has Z_min = R at fr; Parallel has Z_max = R at fr."),
            FormulaEntry("f8", PE4_COURSE_ID, "Unit 2", "3-Phase & Two Wattmeter", "Wye: VL = sqrt(3)*Vp, IL = Ip  |  Delta: VL = Vp, IL = sqrt(3)*Ip\nPT = sqrt(3)*VL*IL*cos(th) = 3*Vp*Ip*cos(th)\nTwo-Watt: PT = W1 + W2, tan(th) = sqrt(3)*(W1-W2)/(W1+W2)", "At PF = 0.5, one wattmeter reads 0."),
            FormulaEntry("f9", PE4_COURSE_ID, "Unit 2", "Transformers", "a = N1/N2 = V1/V2 = I2/I1  |  Z1 = a^2 * Z2\nE = 4.44 * f * N * Phi_max  |  %VR = (VNL - VFL)/VFL * 100%\nMax Eff load fraction: x_max = sqrt(Pcore / Pcu_fl)", "OC test (LV) -> Core loss; SC test (HV) -> Copper loss."),
            FormulaEntry("f10", PE4_COURSE_ID, "Unit 2", "DC & AC Machines", "DC: E = (P*Phi*Z*N)/(60*a) [Lap a=P, Wave a=2]\nGen: Vt = Eg - Ia*Ra  |  Motor: Eb = Vt - Ia*Ra\nIM: Ns = 120f/P, s = (Ns-Nr)/Ns, fr = s*f\nIM Ratio: Pag : Prcu : Pmech = 1 : s : (1 - s)", "Never run a DC Series Motor at no load!"),
            FormulaEntry("f11", PE4_COURSE_ID, "Unit 3", "Semiconductors & Diode", "n * p = ni^2 (Si ni = 1.5e10 cm^-3 at 300 K)\nTemp: dVk/dT = -2 mV/C, Is doubles every +10 C\nShockley: ID = Is*(e^(VD/(n*VT)) - 1), rd = 26 mV / ID", "Ge = 0.3V, Si = 0.7V, GaAs = 1.2V."),
            FormulaEntry("f12", PE4_COURSE_ID, "Unit 3", "Rectifiers & Cap Filter", "HWR: Vdc = Vp/pi, PIV = Vm, r = 1.21, eff = 40.6%\nCT-FWR: Vp = Vm_half - 0.7, PIV = 2*Vm_half\nBridge: Vp = Vm - 1.4, PIV = Vm, r = 0.482, eff = 81.2%\nFilter: Vr(pp) = Vp / (fr*RL*C), Vdc = Vp - Vr(pp)/2", "Full-wave ripple frequency fr = 2 * f_in (120 Hz at 60 Hz)."),
            FormulaEntry("f13", PE4_COURSE_ID, "Unit 3", "Zener Voltage Regulator", "Step 0: VL_open = Vin * RL / (Rs + RL) >= Vz ?\nIS = (Vin - Vz)/Rs, IL = Vz/RL, IZ = IS - IL\nRL_min = Rs*Vz / (Vin - Vz), IZM = PZM / Vz", "Worst-case Zener heating happens at max Vin and no load (IL = 0)."),
            FormulaEntry("f14", PE4_COURSE_ID, "Unit 4", "BJT Core & Biasing", "alpha = beta/(beta+1), beta = alpha/(1-alpha), gamma = beta + 1\nFixed: IB = (VCC-0.7)/RB [S = beta+1]\nEmitter: IB = (VCC-0.7)/(RB + (beta+1)*RE)\nVDB Approx if beta*RE >= 10*R2, else Exact Thevenin", "Area: C > E > B | Doping: E > C > B | Current: IE > IC > IB."),
            FormulaEntry("f15", PE4_COURSE_ID, "Unit 4", "JFET & MOSFET Equations", "IG = 0 => ID = IS (RG drops 0 V!)\nJFET & D-MOSFET: ID = IDSS*(1 - VGS/VP)^2\ngm0 = 2*IDSS/|VP|, gm = gm0*(1 - VGS/VP)\nE-MOSFET: ID = k*(VGS - Vth)^2, k = ID(on)/(VGS(on)-Vth)^2", "Use Casio SHIFT SOLVE for quadratics; reject roots outside valid VGS.")
        )

        val traps = listOf(
            TrapEntry("t1", PE4_COURSE_ID, "Current Divider Numerator", "Putting R1 on top for I1.", "Always put the OPPOSITE resistor on top: I1 = It * R2 / (R1 + R2)."),
            TrapEntry("t2", PE4_COURSE_ID, "Superposition Power", "Adding P1 + P2 from separate source passes.", "Sum linear voltages or currents FIRST, then square for power."),
            TrapEntry("t3", PE4_COURSE_ID, "Area Conversion Trap", "Multiplying cm^2 by 10^-2 instead of 10^-4.", "1 cm^2 = 1e-4 m^2; 1 mm^2 = 1e-6 m^2."),
            TrapEntry("t4", PE4_COURSE_ID, "Peak vs RMS in AC Power", "Using Vm*Im*cos(theta) without 0.5.", "Divide peak amplitudes by sqrt(2), or multiply by 0.5."),
            TrapEntry("t5", PE4_COURSE_ID, "Transformer Reflection", "Multiplying Z2 by turns ratio a instead of a^2.", "Always square the turns ratio: Z1 = a^2 * Z2."),
            TrapEntry("t6", PE4_COURSE_ID, "Bridge Silicon Drop", "Subtracting only 0.7 V in a bridge rectifier.", "Two Si diodes conduct every half cycle -> subtract 1.4 V!"),
            TrapEntry("t7", PE4_COURSE_ID, "Center-Tapped PIV", "Using Vm instead of 2*Vm_half.", "CT-FWR PIV is TWICE Bridge PIV (2*Vm_half vs Vm)."),
            TrapEntry("t8", PE4_COURSE_ID, "Skipping Zener Step 0", "Assuming Vout = Vz and getting negative IZ.", "Check VL_open = Vin * RL/(Rs+RL) >= Vz first!"),
            TrapEntry("t9", PE4_COURSE_ID, "Negative NPN VCE", "Accepting negative VCE from active math.", "Negative VCE means SATURATION (VCE ~ 0.2 V, IC = IC_sat)."),
            TrapEntry("t10", PE4_COURSE_ID, "Extraneous FET Quadratic Root", "Keeping a root where |VGS| > |VP| or VGS < Vth.", "JFET valid root needs 0 < ID < IDSS & |VGS| < |VP|.")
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
