//
//  BadgesView.swift
//  Ahorro
//
//  «Logros»: las 9 insignias de Ahorro para Android. Se calculan con los
//  datos que ya existen; no se guarda nada extra.
//

import SwiftUI

enum Badge: CaseIterable, Identifiable {
    case firstStep, streak7, cells10, halfway, cells50, goalDone, thousand, autopilot, team

    var id: Self { self }

    var title: String {
        switch self {
        case .firstStep: "Primer paso"
        case .streak7: "Racha de 7"
        case .cells10: "10 casillas"
        case .halfway: "A mitad"
        case .cells50: "50 casillas"
        case .goalDone: "Meta cumplida"
        case .thousand: "Club de los mil"
        case .autopilot: "Piloto automático"
        case .team: "En equipo"
        }
    }

    var symbol: String {
        switch self {
        case .firstStep: "checkmark"
        case .streak7: "flame.fill"
        case .cells10: "square.grid.2x2.fill"
        case .halfway: "flag.fill"
        case .cells50: "bolt.fill"
        case .goalDone: "party.popper.fill"
        case .thousand: "banknote.fill"
        case .autopilot: "calendar.badge.clock"
        case .team: "person.2.fill"
        }
    }

    func doneText(currency: AppCurrency) -> String {
        switch self {
        case .firstStep: "Marcaste tu primera casilla"
        case .streak7: "7 días seguidos ahorrando"
        case .cells10: "Ya marcaste 10"
        case .halfway: "Una meta al 50 %"
        case .cells50: "Constancia total"
        case .goalDone: "Llegaste al 100 %"
        case .thousand: "Ahorraste \(fmt(1000, currency: currency))"
        case .autopilot: "Un depósito programado"
        case .team: "Ahorras en grupo"
        }
    }
}

struct BadgeState: Identifiable {
    let badge: Badge
    let progress: Double
    let target: Double
    var earned: Bool { progress >= target }
    var id: Badge { badge }
}

struct StreakInfo {
    let current: Int
    let best: Int
    let activeDays: Int
}

enum Streak {
    /// Días locales seguidos con al menos un aporte. La racha sigue viva si el
    /// último día con ahorro es hoy o ayer.
    static func compute(_ dates: [Date], today: Date = Date(), calendar: Calendar = .current) -> StreakInfo {
        let todayStart = calendar.startOfDay(for: today)
        let days = Set(dates.map { calendar.startOfDay(for: $0) }.filter { $0 <= todayStart }).sorted()
        guard !days.isEmpty else { return StreakInfo(current: 0, best: 0, activeDays: 0) }
        var best = 0
        var run = 0
        var previous: Date?
        for day in days {
            if let previous, calendar.date(byAdding: .day, value: 1, to: previous) == day {
                run += 1
            } else {
                run = 1
            }
            best = max(best, run)
            previous = day
        }
        let set = Set(days)
        let yesterday = calendar.date(byAdding: .day, value: -1, to: todayStart) ?? todayStart
        var anchor: Date? = set.contains(todayStart) ? todayStart : (set.contains(yesterday) ? yesterday : nil)
        var current = 0
        while let day = anchor, set.contains(day) {
            current += 1
            anchor = calendar.date(byAdding: .day, value: -1, to: day)
        }
        return StreakInfo(current: current, best: best, activeDays: days.count)
    }

    static func savingDays(of goal: Goal) -> [Date] {
        goal.deposits.filter { $0.amount > 0 }.map(\.date)
    }
}

enum Badges {
    static func compute(goals: [Goal], joinedShared: Bool) -> [BadgeState] {
        let marked = Double(goals.reduce(0) { $0 + $1.cellsDone })
        let bestStreak = Double(goals.map { Streak.compute(Streak.savingDays(of: $0)).best }.max() ?? 0)
        let bestPercent = goals.map { ($0.progress * 100).rounded(.down) }.max() ?? 0
        let saved = max(0, goals.filter { !$0.archived }.reduce(0) { $0 + $1.saved })
        let autopilot = goals.contains { goal in goal.recurringDeposits.contains { $0.isEnabled } }
        return [
            BadgeState(badge: .firstStep, progress: min(marked, 1), target: 1),
            BadgeState(badge: .streak7, progress: min(bestStreak, 7), target: 7),
            BadgeState(badge: .cells10, progress: min(marked, 10), target: 10),
            BadgeState(badge: .halfway, progress: min(bestPercent, 50), target: 50),
            BadgeState(badge: .cells50, progress: min(marked, 50), target: 50),
            BadgeState(badge: .goalDone, progress: min(bestPercent, 100), target: 100),
            BadgeState(badge: .thousand, progress: min(saved, 1000), target: 1000),
            BadgeState(badge: .autopilot, progress: autopilot ? 1 : 0, target: 1),
            BadgeState(badge: .team, progress: joinedShared ? 1 : 0, target: 1),
        ]
    }
}

struct BadgesView: View {
    @EnvironmentObject private var store: Store
    @EnvironmentObject private var settings: AppSettings

    private var states: [BadgeState] {
        Badges.compute(goals: store.goals, joinedShared: settings.hasJoinedSharedGoal)
    }

    var body: some View {
        let states = self.states
        let earned = states.filter(\.earned).count
        ScrollView {
            VStack(spacing: 18) {
                HStack(spacing: 16) {
                    ZStack {
                        Circle().stroke(Color.chipC, lineWidth: 6)
                        Circle()
                            .trim(from: 0, to: Double(earned) / Double(states.count))
                            .stroke(Color.accentC, style: StrokeStyle(lineWidth: 6, lineCap: .round))
                            .rotationEffect(.degrees(-90))
                        Text("\(earned)/\(states.count)")
                            .font(.system(size: 18, weight: .bold, design: .rounded))
                            .foregroundColor(.textC)
                    }
                    .frame(width: 74, height: 74)
                    VStack(alignment: .leading, spacing: 4) {
                        Text(earned == states.count ? "¡Todos los logros!" : "Llevas \(earned) de \(states.count) logros")
                            .font(.system(size: 17, weight: .semibold, design: .rounded))
                            .foregroundColor(.textC)
                        Text("Cada casilla cuenta. Desbloquea insignias mientras ahorras.")
                            .font(.system(size: 13, design: .rounded))
                            .foregroundColor(.mutedC)
                    }
                    Spacer(minLength: 0)
                }
                .padding(18)
                .background(Color.surface)
                .clipShape(RoundedRectangle(cornerRadius: 26))

                LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 10), count: 3), spacing: 20) {
                    ForEach(states) { state in
                        BadgeCell(state: state, currency: settings.currency)
                    }
                }
                .padding(.top, 4)
            }
            .padding(18)
            .padding(.bottom, 30)
        }
        .background(Color.bg.ignoresSafeArea())
        .navigationTitle("Logros")
        .navigationBarTitleDisplayMode(.large)
    }
}

private struct BadgeCell: View {
    let state: BadgeState
    let currency: AppCurrency

    var body: some View {
        VStack(spacing: 6) {
            Image(systemName: state.badge.symbol)
                .font(.system(size: 24, weight: .semibold))
                .foregroundColor(state.earned ? .white : .mutedC)
                .frame(width: 66, height: 66)
                .background(
                    Circle().fill(state.earned
                                  ? AnyShapeStyle(LinearGradient(colors: [Color.accentC.opacity(0.85), Color.accentC],
                                                                 startPoint: .top, endPoint: .bottom))
                                  : AnyShapeStyle(Color.surface2))
                )
                .shadow(color: state.earned ? Color.accentC.opacity(0.35) : .clear, radius: 8, y: 4)
            Text(state.badge.title)
                .font(.system(size: 14, weight: .semibold, design: .rounded))
                .foregroundColor(.textC)
                .multilineTextAlignment(.center)
            Text(state.earned ? state.badge.doneText(currency: currency) : progressText)
                .font(.system(size: 12, design: .rounded))
                .foregroundColor(.mutedC)
                .multilineTextAlignment(.center)
        }
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .combine)
        .accessibilityLabel("\(state.badge.title), \(state.earned ? "conseguido" : progressText)")
    }

    private var progressText: String {
        if state.badge == .thousand {
            return "\(fmt(state.progress, currency: currency)) de \(fmt(state.target, currency: currency))"
        }
        return "\(Int(state.progress))/\(Int(state.target))"
    }
}
