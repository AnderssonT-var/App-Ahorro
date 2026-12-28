//
//  AhorroApp.swift
//  Ahorro
//
//  Created by Andersson Toapanta on 11/8/26.
//

import SwiftUI
import Foundation
import Combine
import WidgetKit
import UIKit

// MARK: - Colores

extension Color {
    init(hex: String) {
        let scanner = Scanner(string: hex.trimmingCharacters(in: .init(charactersIn: "#")))
        var rgb: UInt64 = 0
        scanner.scanHexInt64(&rgb)
        self.init(
            red: Double((rgb & 0xFF0000) >> 16) / 255,
            green: Double((rgb & 0x00FF00) >> 8) / 255,
            blue: Double(rgb & 0x0000FF) / 255
        )
    }

    // Los colores de la app viven en AppTheme.swift (temas como en Android).
}

// MARK: - Modelos y generador

enum DepositType: String, Codable {
    case cell
    case manual
    case recurring
    /// Dinero que se sacó de la meta: el monto se guarda en negativo.
    case withdrawal
}

/// La frecuencia con la que un depósito programado vuelve a generarse.
enum RecurrenceFrequency: String, Codable, CaseIterable, Identifiable {
    case weekly
    case biweekly
    case monthly

    var id: String { rawValue }

    var title: String {
        switch self {
        case .weekly: "Semanal"
        case .biweekly: "Quincenal"
        case .monthly: "Mensual"
        }
    }

    fileprivate func nextDate(after date: Date, calendar: Calendar) -> Date? {
        switch self {
        case .weekly:
            calendar.date(byAdding: .weekOfYear, value: 1, to: date)
        case .biweekly:
            calendar.date(byAdding: .weekOfYear, value: 2, to: date)
        case .monthly:
            calendar.date(byAdding: .month, value: 1, to: date)
        }
    }
}

/// Configuración persistente de un depósito que se registra con una frecuencia
/// determinada. `nextDueDate` permite retomar el calendario sin duplicar los
/// movimientos generados al volver a abrir la app.
struct RecurringDeposit: Identifiable, Codable, Equatable {
    var id: UUID
    var amount: Double
    var note: String?
    var frequency: RecurrenceFrequency
    var firstDate: Date
    var nextDueDate: Date
    var isEnabled: Bool
    var createdAt: Date

    init(
        id: UUID = UUID(),
        amount: Double,
        note: String? = nil,
        frequency: RecurrenceFrequency,
        firstDate: Date,
        nextDueDate: Date? = nil,
        isEnabled: Bool = true,
        createdAt: Date = Date()
    ) {
        self.id = id
        self.amount = amount
        self.note = note
        self.frequency = frequency
        self.firstDate = firstDate
        self.nextDueDate = nextDueDate ?? firstDate
        self.isEnabled = isEnabled
        self.createdAt = createdAt
    }

    private enum CodingKeys: String, CodingKey {
        case id, amount, note, frequency, firstDate, nextDueDate, isEnabled, createdAt
    }

    /// Las versiones previas no tenían depósitos recurrentes. Aunque esta
    /// estructura sea nueva, toleramos datos incompletos para que una copia de
    /// seguridad nunca impida abrir la app.
    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        id = try container.decodeIfPresent(UUID.self, forKey: .id) ?? UUID()
        amount = try container.decodeIfPresent(Double.self, forKey: .amount) ?? 0
        note = try container.decodeIfPresent(String.self, forKey: .note)
        frequency = try container.decodeIfPresent(RecurrenceFrequency.self, forKey: .frequency) ?? .weekly
        firstDate = try container.decodeIfPresent(Date.self, forKey: .firstDate) ?? Date()
        nextDueDate = try container.decodeIfPresent(Date.self, forKey: .nextDueDate) ?? firstDate
        isEnabled = try container.decodeIfPresent(Bool.self, forKey: .isEnabled) ?? true
        createdAt = try container.decodeIfPresent(Date.self, forKey: .createdAt) ?? firstDate
    }
}

struct Deposit: Identifiable, Codable, Equatable {
    var id = UUID()
    var type: DepositType
    var idx: Int?
    var amount: Double
    var note: String?
    var date: Date

    /// Se rellena solo para movimientos creados desde una recurrencia. Junto
    /// con `recurrenceOccurrenceDate` forma una identidad estable que evita
    /// duplicados si la app se cierra durante el procesamiento.
    var recurringDepositID: UUID?
    var recurrenceOccurrenceDate: Date?

    init(
        id: UUID = UUID(),
        type: DepositType,
        idx: Int? = nil,
        amount: Double,
        note: String? = nil,
        date: Date,
        recurringDepositID: UUID? = nil,
        recurrenceOccurrenceDate: Date? = nil
    ) {
        self.id = id
        self.type = type
        self.idx = idx
        self.amount = amount
        self.note = note
        self.date = date
        self.recurringDepositID = recurringDepositID
        self.recurrenceOccurrenceDate = recurrenceOccurrenceDate
    }
}

struct Goal: Identifiable, Codable, Equatable {
    var id: UUID
    var name: String
    var target: Double
    var amounts: [Double]
    /// Conserva la intención original de la tabla para poder recalcular las
    /// casillas pendientes sin arrastrar importes antiguos o ya vacíos.
    var tableStyle: TableStyle
    var deposits: [Deposit]
    var createdAt: Date
    /// Fecha de la última modificación local. Permite combinar metas que se
    /// editaron en dispositivos distintos antes de la siguiente sincronización.
    var updatedAt: Date

    /// Información opcional de las funciones nuevas. Son opcionales para que
    /// los JSON de versiones anteriores sigan decodificando sin migraciones.
    var deadline: Date?
    var iconName: String?
    var themeName: String?
    var coverImageFileName: String?
    /// Una frase corta que recuerda por qué esta meta importa. Se muestra en
    /// la portada para que acompañe el avance diario.
    var motivation: String?
    var recurringDeposits: [RecurringDeposit]
    /// Categoría para los filtros de Inicio (clave de `GoalCategory`).
    var category: String?
    /// Las metas archivadas salen de la lista principal sin borrarse.
    var archived: Bool

    init(
        id: UUID = UUID(),
        name: String,
        target: Double,
        amounts: [Double],
        tableStyle: TableStyle = .sequential,
        deposits: [Deposit] = [],
        createdAt: Date = Date(),
        updatedAt: Date = Date(),
        deadline: Date? = nil,
        iconName: String? = nil,
        themeName: String? = nil,
        coverImageFileName: String? = nil,
        motivation: String? = nil,
        recurringDeposits: [RecurringDeposit] = [],
        category: String? = nil,
        archived: Bool = false
    ) {
        self.id = id
        self.name = name
        self.target = target
        self.amounts = amounts
        self.tableStyle = tableStyle
        self.deposits = deposits
        self.createdAt = createdAt
        self.updatedAt = updatedAt
        self.deadline = deadline
        self.iconName = iconName
        self.themeName = themeName
        self.coverImageFileName = coverImageFileName
        self.motivation = motivation
        self.recurringDeposits = recurringDeposits
        self.category = category
        self.archived = archived
    }

    private enum CodingKeys: String, CodingKey {
        case id, name, target, amounts, tableStyle, deposits, createdAt, updatedAt
        case deadline, iconName, themeName, coverImageFileName, motivation, recurringDeposits
        case category, archived
    }

    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        id = try container.decodeIfPresent(UUID.self, forKey: .id) ?? UUID()
        name = try container.decodeIfPresent(String.self, forKey: .name) ?? "Meta de ahorro"
        target = try container.decodeIfPresent(Double.self, forKey: .target) ?? 0
        amounts = try container.decodeIfPresent([Double].self, forKey: .amounts) ?? []
        // Las tablas de las primeras versiones eran secuenciales; usar ese
        // valor por defecto además corrige automáticamente sus recálculos.
        tableStyle = try container.decodeIfPresent(TableStyle.self, forKey: .tableStyle) ?? .sequential
        deposits = try container.decodeIfPresent([Deposit].self, forKey: .deposits) ?? []
        createdAt = try container.decodeIfPresent(Date.self, forKey: .createdAt) ?? Date()
        updatedAt = try container.decodeIfPresent(Date.self, forKey: .updatedAt) ?? createdAt
        deadline = try container.decodeIfPresent(Date.self, forKey: .deadline)
        iconName = try container.decodeIfPresent(String.self, forKey: .iconName)
        themeName = try container.decodeIfPresent(String.self, forKey: .themeName)
        coverImageFileName = try container.decodeIfPresent(String.self, forKey: .coverImageFileName)
        motivation = try container.decodeIfPresent(String.self, forKey: .motivation)
        recurringDeposits = try container.decodeIfPresent([RecurringDeposit].self, forKey: .recurringDeposits) ?? []
        category = try container.decodeIfPresent(String.self, forKey: .category)
        archived = try container.decodeIfPresent(Bool.self, forKey: .archived) ?? false
    }

    var goalCategory: GoalCategory { GoalCategory(rawValue: category ?? "") ?? .other }

    var saved: Double { deposits.reduce(0) { $0 + $1.amount } }
    var progress: Double { target > 0 ? min(1, saved / target) : 0 }
    var remaining: Double { max(0, target - saved) }
    var cellsDone: Int { deposits.filter { $0.type == .cell }.count }
    func isCellDone(_ index: Int) -> Bool { deposits.contains { $0.type == .cell && $0.idx == index } }
    var activeCellIndices: [Int] {
        let indices = amounts.indices.filter { isCellDone($0) || amounts[$0] > 0.000_001 }
        // Tras un recálculo las casillas conservan su identificador interno
        // (para no alterar las marcadas), pero se presentan en orden de monto
        // para que una tabla secuencial siempre se lea de menor a mayor.
        guard tableStyle == .sequential else { return indices }
        return indices.sorted {
            amounts[$0] == amounts[$1] ? $0 < $1 : amounts[$0] < amounts[$1]
        }
    }
    var pendingCellCount: Int {
        amounts.indices.filter { !isCellDone($0) && amounts[$0] > 0.000_001 }.count
    }
}

enum TableStyle: String, CaseIterable, Codable { case sequential = "Secuencial", pattern = "Patrón variado" }

enum TableGenerator {
    static func niceRound(_ value: Double) -> Double {
        if value >= 100 { return (value / 10).rounded() * 10 }
        if value >= 20 { return (value / 5).rounded() * 5 }
        return max(1, value.rounded())
    }

    static func sequential(target: Double) -> [Double] {
        guard target > 0 else { return [] }

        // Añade el resto como una casilla independiente. El generador anterior
        // lo sumaba a la última casilla: para una meta de $1.500 podía convertir
        // el $54 final en $69, dejando una tabla que ya no era secuencial.
        let wholePart = Int(target.rounded(.down))
        var amounts: [Double] = []
        var sum = 0
        var next = 1
        while sum + next <= wholePart {
            amounts.append(Double(next))
            sum += next
            next += 1
        }

        let remainder = target - Double(sum)
        if remainder > 0.000_001 {
            amounts.append(remainder)
        }
        return amounts.sorted()
    }

    static func pattern(target: Double, count: Int) -> [Double] {
        let multipliers: [Double] = [0.5, 1, 0.25, 1, 0.5, 1, 0.75, 1, 0.75, 1]
        var amounts = (0..<count).map { niceRound(target / Double(count) * multipliers[$0 % multipliers.count]) }
        amounts[amounts.count - 1] = max(1, amounts.last! + target - amounts.reduce(0, +))
        return amounts
    }
}

// MARK: - Persistencia

@MainActor
final class Store: ObservableObject {
    @Published var goals: [Goal] = [] {
        didSet {
            save()
            publishWidgetSnapshot()
            refreshSmartReminder()
#if CLOUDKIT_SYNC
            if !isApplyingCloudSnapshot {
                scheduleCloudSync()
            }
#endif
        }
    }
    @Published private(set) var cloudSyncStatus: CloudSyncStatus = .disabled

    private var isProcessingRecurrences = false
#if CLOUDKIT_SYNC
    private var isApplyingCloudSnapshot = false
    private var cloudSyncTask: Task<Void, Never>?
    // No se instancia CKContainer en la versión local. Hacerlo incluso sin
    // sincronizar provoca un cierre al arrancar en un dispositivo firmado con
    // Personal Team, pues la app no incluye la capacidad de iCloud.
    private lazy var cloudSyncService: CloudKitSyncService? = {
        guard AppSettings.iCloudSyncAvailable else { return nil }
        return CloudKitSyncService()
    }()
    private var cloudTombstones = AhorroCloudTombstones()
    private let cloudTombstonesKey = "cloudSync.tombstones"
#endif

    private let fileURL: URL = {
        FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
            .appendingPathComponent("ahorro_goals.json")
    }()

    init() {
#if CLOUDKIT_SYNC
        loadCloudTombstones()
#endif
        load()
        processPendingWidgetAction()
        publishWidgetSnapshot()
        refreshSmartReminder()
    }

    func load() {
        if let data = try? Data(contentsOf: fileURL) {
            let decoder = JSONDecoder()
            decoder.dateDecodingStrategy = .iso8601
            if let savedGoals = try? decoder.decode([Goal].self, from: data) {
                var repairedGoals = savedGoals
                for index in repairedGoals.indices {
                    let before = repairedGoals[index].amounts
                    rebalancePendingCells(of: &repairedGoals[index])
                    if repairedGoals[index].amounts != before {
                        repairedGoals[index].updatedAt = Date()
                    }
                }
                goals = repairedGoals
            }
        }
        processDueRecurringDeposits()
        refreshSmartReminder()
    }

    func save() {
        let encoder = JSONEncoder()
        encoder.dateEncodingStrategy = .iso8601
        if let data = try? encoder.encode(goals) { try? data.write(to: fileURL, options: .atomic) }
    }

    /// Activa o pausa CloudKit desde Ajustes. La primera activación descarga
    /// las metas existentes y las combina con las que ya están en este equipo.
    func setCloudSyncEnabled(_ enabled: Bool) {
#if CLOUDKIT_SYNC
        guard AppSettings.iCloudSyncAvailable else {
            AppSettings.shared.iCloudEnabled = false
            cloudSyncTask?.cancel()
            cloudSyncTask = nil
            cloudSyncStatus = .disabled
            return
        }
        guard enabled else {
            cloudSyncTask?.cancel()
            cloudSyncTask = nil
            cloudSyncStatus = .disabled
            return
        }
        syncWithICloud()
#else
        AppSettings.shared.iCloudEnabled = false
        cloudSyncStatus = .disabled
#endif
    }

    func syncWithICloud() {
#if CLOUDKIT_SYNC
        guard AppSettings.iCloudSyncAvailable, AppSettings.shared.iCloudEnabled else {
            cloudSyncStatus = .disabled
            return
        }
        guard let cloudSyncService else {
            cloudSyncStatus = .disabled
            return
        }

        cloudSyncTask?.cancel()
        let snapshot = AhorroCloudSnapshot(goals: goals, tombstones: cloudTombstones)
        let currencyCode = AppSettings.shared.currency.currencyCode
        cloudSyncStatus = .syncing

        cloudSyncTask = Task { [weak self, cloudSyncService] in
            do {
                // Agrupa los cambios consecutivos que ocurren al marcar varias
                // casillas, sin retrasar la primera sincronización perceptible.
                try await Task.sleep(for: .milliseconds(350))
                try Task.checkCancellation()
                let remoteSnapshot = try await cloudSyncService.synchronize(
                    localSnapshot: snapshot,
                    currencyCode: currencyCode
                )
                try Task.checkCancellation()
                self?.applyCloudSnapshot(remoteSnapshot)
            } catch is CancellationError {
                // Un cambio nuevo inicia una tarea más reciente; no mostramos
                // un error por una sincronización reemplazada intencionalmente.
            } catch {
                self?.cloudSyncStatus = .unavailable(error.localizedDescription)
            }
        }
#else
        cloudSyncStatus = .disabled
#endif
    }

    private func publishWidgetSnapshot() {
        let defaults = UserDefaults(suiteName: AhorroWidgetData.appGroup)
        let widgetGoal = goals.first(where: { $0.progress < 1 }) ?? goals.first

        guard let goal = widgetGoal else {
            defaults?.set(false, forKey: AhorroWidgetData.hasGoalKey)
            AhorroWidgetData.clearActionSnapshot(in: defaults)
            WidgetCenter.shared.reloadTimelines(ofKind: AhorroWidgetData.kind)
            return
        }

        defaults?.set(true, forKey: AhorroWidgetData.hasGoalKey)
        defaults?.set(goal.name, forKey: AhorroWidgetData.nameKey)
        defaults?.set(goal.saved, forKey: AhorroWidgetData.savedKey)
        defaults?.set(goal.target, forKey: AhorroWidgetData.targetKey)
        defaults?.set(goal.progress, forKey: AhorroWidgetData.progressKey)
        defaults?.set(goal.pendingCellCount, forKey: AhorroWidgetData.stepsRemainingKey)

        // Contrato con el widget: muestra estos valores y, para pedir que se
        // marque la siguiente casilla, escribe `markNextCell` en
        // `widget.pendingAction` (con un UUID único en pendingActionID).
        defaults?.set(goal.id.uuidString, forKey: AhorroWidgetData.goalIDKey)
        if let nextIndex = goal.activeCellIndices.first(where: { !goal.isCellDone($0) }) {
            defaults?.set(nextIndex, forKey: AhorroWidgetData.nextCellIndexKey)
            defaults?.set(goal.amounts[nextIndex], forKey: AhorroWidgetData.nextCellAmountKey)
            defaults?.set(true, forKey: AhorroWidgetData.canMarkNextCellKey)
        } else {
            defaults?.removeObject(forKey: AhorroWidgetData.nextCellIndexKey)
            defaults?.removeObject(forKey: AhorroWidgetData.nextCellAmountKey)
            defaults?.set(false, forKey: AhorroWidgetData.canMarkNextCellKey)
        }
        WidgetCenter.shared.reloadTimelines(ofKind: AhorroWidgetData.kind)
    }

    @discardableResult
    func addGoal(
        name: String,
        target: Double,
        style: TableStyle,
        count: Int,
        deadline: Date? = nil,
        iconName: String? = nil,
        themeName: String? = nil,
        coverImageFileName: String? = nil,
        motivation: String? = nil,
        recurringDeposits: [RecurringDeposit] = [],
        category: GoalCategory = .other,
        customAmounts: [Double]? = nil,
        initialSaved: Double = 0
    ) -> Goal {
        let amounts = customAmounts
            ?? (style == .sequential ? TableGenerator.sequential(target: target) : TableGenerator.pattern(target: target, count: count))
        let goal = Goal(
            name: name.isEmpty ? "Meta de ahorro" : name,
            target: amounts.reduce(0, +),
            amounts: amounts,
            tableStyle: style,
            deadline: deadline,
            iconName: iconName,
            themeName: themeName,
            coverImageFileName: coverImageFileName,
            motivation: normalizedNote(motivation ?? ""),
            recurringDeposits: recurringDeposits,
            category: category.rawValue
        )
        var newGoal = goal
        if initialSaved > 0 {
            newGoal.deposits.append(
                Deposit(type: .manual, idx: nil, amount: initialSaved, note: "Ya ahorrado", date: Date())
            )
        }
        goals.insert(newGoal, at: 0)
        processDueRecurringDeposits()
        return goal
    }

    func deleteGoal(_ goal: Goal) {
#if CLOUDKIT_SYNC
        cloudTombstones.deletedGoals[goal.id.uuidString] = Date()
        saveCloudTombstones()
#endif
        goals.removeAll { $0.id == goal.id }
        GoalCoverStore.remove(named: goal.coverImageFileName)
        processDueRecurringDeposits()
    }

    func resetProgress(_ goal: Goal) {
        let now = Date()
        update(goal) { current in
            current.deposits.removeAll()
            // Al reiniciar, las recurrencias siguen configuradas pero no
            // recrean de inmediato todos los movimientos históricos.
            for index in current.recurringDeposits.indices where current.recurringDeposits[index].isEnabled {
                var nextDate = current.recurringDeposits[index].nextDueDate
                var safeguards = 0
                while nextDate <= now, safeguards < 10_000,
                      let followingDate = current.recurringDeposits[index].frequency.nextDate(after: nextDate, calendar: .current),
                      followingDate > nextDate {
                    nextDate = followingDate
                    safeguards += 1
                }
                current.recurringDeposits[index].nextDueDate = nextDate
            }
        }
    }

    func rename(_ goal: Goal, to name: String) {
        let trimmed = name.trimmingCharacters(in: .whitespaces)
        guard !trimmed.isEmpty else { return }
        update(goal) { $0.name = trimmed }
    }

    /// Guarda identidad visual opcional de una meta. Las imágenes se guardan
    /// localmente por su nombre de archivo, no dentro del JSON de las metas.
    func updateGoalAppearance(
        _ goal: Goal,
        iconName: String?,
        themeName: String?,
        coverImageFileName: String?
    ) {
        let previousCoverFileName = goal.coverImageFileName
        update(goal) { current in
            current.iconName = iconName
            current.themeName = themeName
            current.coverImageFileName = coverImageFileName
        }

        // Una portada nueva se guarda con un nombre distinto solo si el
        // usuario la reemplaza. Limpiamos la anterior después de actualizar
        // el modelo, sin borrar el archivo si ambos nombres coinciden.
        if previousCoverFileName != coverImageFileName {
            GoalCoverStore.remove(named: previousCoverFileName)
        }
    }

    func updateDeadline(_ goal: Goal, deadline: Date?) {
        update(goal) { $0.deadline = deadline }
    }

    /// Cambia el valor final y redistribuye únicamente las casillas que aún
    /// no se han marcado. Los depósitos y las casillas completadas quedan
    /// intactos, incluso si se modifica la meta varias veces.
    func updateTarget(_ goal: Goal, target: Double) {
        guard target.isFinite else { return }
        update(goal) { current in
            guard target >= current.saved else { return }
            current.target = target
        }
    }

    func updateMotivation(_ goal: Goal, motivation: String) {
        update(goal) { $0.motivation = normalizedNote(motivation) }
    }

    func toggleCell(_ goal: Goal, index: Int) {
        guard goal.amounts.indices.contains(index) else { return }
        update(goal) { current in
            if let existing = current.deposits.firstIndex(where: { $0.type == .cell && $0.idx == index }) {
                current.deposits.remove(at: existing)
            } else {
                current.deposits.append(Deposit(type: .cell, idx: index, amount: current.amounts[index], date: Date()))
            }
        }
    }

    /// Registra un retiro: baja el avance pero deja las casillas marcadas.
    func withdraw(_ goal: Goal, amount: Double, note: String) {
        guard amount > 0, amount <= goal.saved + 0.000_001 else { return }
        update(goal) {
            $0.deposits.append(
                Deposit(type: .withdrawal, idx: nil, amount: -amount, note: normalizedNote(note), date: Date())
            )
        }
    }

    /// Trae metas de una copia: reemplaza las que ya existen (mismo id) y
    /// agrega las demás. Devuelve cuántas metas se recuperaron.
    @discardableResult
    func restore(_ incoming: [Goal]) -> Int {
        for var goal in incoming {
            goal.updatedAt = Date()
            if let index = goals.firstIndex(where: { $0.id == goal.id }) {
                goals[index] = goal
            } else {
                goals.append(goal)
            }
        }
        return incoming.count
    }

    func setArchived(_ goal: Goal, _ archived: Bool) {
        update(goal) { $0.archived = archived }
    }

    func setCategory(_ goal: Goal, _ category: GoalCategory) {
        update(goal) { $0.category = category.rawValue }
    }

    func addManualDeposit(_ goal: Goal, amount: Double, note: String, date: Date = Date()) {
        guard amount > 0 else { return }
        update(goal) {
            $0.deposits.append(
                Deposit(type: .manual, idx: nil, amount: amount, note: normalizedNote(note), date: date)
            )
        }
    }

    /// Edita únicamente un movimiento manual. Las casillas y los movimientos
    /// creados por recurrencias conservan su propia lógica de control.
    func updateDeposit(_ goal: Goal, deposit: Deposit, amount: Double, note: String, date: Date) {
        guard amount > 0, deposit.type == .manual else { return }
        update(goal) { current in
            guard let index = current.deposits.firstIndex(where: { $0.id == deposit.id && $0.type == .manual }) else { return }
            current.deposits[index].amount = amount
            current.deposits[index].note = normalizedNote(note)
            current.deposits[index].date = date
        }
    }

    func deleteManualDeposit(_ goal: Goal, deposit: Deposit) {
        guard deposit.type == .manual else { return }
        update(goal) { current in
            current.deposits.removeAll { $0.id == deposit.id && $0.type == .manual }
        }
    }

    /// Se mantiene para las pantallas existentes, que también permiten borrar
    /// una casilla desde el historial. Las nuevas pantallas de edición manual
    /// deben usar `deleteManualDeposit(_:deposit:)`.
    func deleteDeposit(_ goal: Goal, deposit: Deposit) {
        update(goal) { $0.deposits.removeAll { $0.id == deposit.id } }
    }

    func addRecurringDeposit(
        _ goal: Goal,
        amount: Double,
        note: String,
        frequency: RecurrenceFrequency,
        firstDate: Date
    ) {
        guard amount > 0 else { return }
        update(goal) { current in
            current.recurringDeposits.append(
                RecurringDeposit(
                    amount: amount,
                    note: normalizedNote(note),
                    frequency: frequency,
                    firstDate: firstDate
                )
            )
        }
    }

    func updateRecurringDeposit(
        _ goal: Goal,
        recurring: RecurringDeposit,
        amount: Double,
        note: String,
        frequency: RecurrenceFrequency,
        firstDate: Date,
        isEnabled: Bool
    ) {
        guard amount > 0 else { return }
        update(goal) { current in
            guard let index = current.recurringDeposits.firstIndex(where: { $0.id == recurring.id }) else { return }
            current.recurringDeposits[index].amount = amount
            current.recurringDeposits[index].note = normalizedNote(note)
            current.recurringDeposits[index].frequency = frequency
            current.recurringDeposits[index].firstDate = firstDate
            current.recurringDeposits[index].nextDueDate = firstDate
            current.recurringDeposits[index].isEnabled = isEnabled
        }
    }

    func setRecurringDepositEnabled(_ goal: Goal, recurring: RecurringDeposit, isEnabled: Bool) {
        update(goal) { current in
            guard let index = current.recurringDeposits.firstIndex(where: { $0.id == recurring.id }) else { return }
            current.recurringDeposits[index].isEnabled = isEnabled
        }
    }

    func deleteRecurringDeposit(_ goal: Goal, recurring: RecurringDeposit) {
        update(goal) { current in
            current.recurringDeposits.removeAll { $0.id == recurring.id }
        }
    }

    /// Procesa recurrencias pendientes de forma idempotente. Aunque la app se
    /// cerrase entre guardar un movimiento y adelantar su fecha, la búsqueda de
    /// la ocurrencia ya creada impide que se sume dos veces.
    func processDueRecurringDeposits(now: Date = Date(), calendar: Calendar = .current) {
        guard !isProcessingRecurrences else { return }

        var updatedGoals = goals
        var didChange = false

        for goalIndex in updatedGoals.indices {
            var addedDepositForGoal = false
            for recurrenceIndex in updatedGoals[goalIndex].recurringDeposits.indices {
                guard updatedGoals[goalIndex].recurringDeposits[recurrenceIndex].isEnabled,
                      updatedGoals[goalIndex].recurringDeposits[recurrenceIndex].amount > 0 else { continue }

                var recurrence = updatedGoals[goalIndex].recurringDeposits[recurrenceIndex]
                var processedOccurrences = 0

                // El límite solo protege de datos dañados (por ejemplo, una
                // fecha que no avanza); 10 000 cubre décadas de recurrencias.
                while recurrence.nextDueDate <= now, processedOccurrences < 10_000 {
                    let occurrenceDate = recurrence.nextDueDate
                    let alreadyGenerated = updatedGoals[goalIndex].deposits.contains { deposit in
                        guard deposit.type == .recurring, deposit.recurringDepositID == recurrence.id else { return false }
                        return calendar.isDate(deposit.recurrenceOccurrenceDate ?? deposit.date, inSameDayAs: occurrenceDate)
                    }

                    if !alreadyGenerated {
                        updatedGoals[goalIndex].deposits.append(
                            Deposit(
                                type: .recurring,
                                amount: recurrence.amount,
                                note: recurrence.note,
                                date: occurrenceDate,
                                recurringDepositID: recurrence.id,
                                recurrenceOccurrenceDate: occurrenceDate
                            )
                        )
                        addedDepositForGoal = true
                        didChange = true
                    }

                    guard let followingDate = recurrence.frequency.nextDate(after: occurrenceDate, calendar: calendar),
                          followingDate > occurrenceDate else { break }
                    recurrence.nextDueDate = followingDate
                    processedOccurrences += 1
                    didChange = true
                }

                if updatedGoals[goalIndex].recurringDeposits[recurrenceIndex] != recurrence {
                    updatedGoals[goalIndex].recurringDeposits[recurrenceIndex] = recurrence
                    didChange = true
                }
            }
            if addedDepositForGoal {
                rebalancePendingCells(of: &updatedGoals[goalIndex])
                updatedGoals[goalIndex].updatedAt = now
            }
        }

        guard didChange else { return }
        isProcessingRecurrences = true
        goals = updatedGoals
        isProcessingRecurrences = false
    }

    /// Lee la solicitud compartida que deja el widget y marca exactamente la
    /// casilla que éste publicó. Se puede invocar con seguridad al abrir la
    /// app o cuando esta vuelve a primer plano.
    func processPendingWidgetAction() {
        let defaults = UserDefaults(suiteName: AhorroWidgetData.appGroup)
        guard defaults?.string(forKey: AhorroWidgetData.pendingActionKey) == AhorroWidgetData.markNextCellAction else { return }

        let actionID = defaults?.string(forKey: AhorroWidgetData.pendingActionIDKey) ?? UUID().uuidString
        defaults?.set(actionID, forKey: AhorroWidgetData.pendingActionIDKey)

        defer { AhorroWidgetData.clearPendingAction(in: defaults) }

        // Una acción repetida tras un relanzamiento no debe marcar una segunda
        // casilla. El identificador se guarda dentro del mismo App Group.
        guard defaults?.string(forKey: AhorroWidgetData.lastProcessedActionIDKey) != actionID else {
            // Si el sistema vuelve a entregar la misma intención, conserva el
            // resultado canónico de la app y limpia el estado optimista.
            publishWidgetSnapshot()
            return
        }
        guard let rawGoalID = defaults?.string(forKey: AhorroWidgetData.goalIDKey),
              let goalID = UUID(uuidString: rawGoalID),
              let goalIndex = goals.firstIndex(where: { $0.id == goalID }),
              let nextIndex = defaults?.object(forKey: AhorroWidgetData.nextCellIndexKey) as? Int,
              goals[goalIndex].amounts.indices.contains(nextIndex),
              goals[goalIndex].amounts[nextIndex] > 0.000_001,
              !goals[goalIndex].isCellDone(nextIndex) else {
            defaults?.set(actionID, forKey: AhorroWidgetData.lastProcessedActionIDKey)
            // El widget pudo mostrar datos que cambiaron antes de que la app
            // consumiera la acción. Publicamos de nuevo la fuente canónica en
            // vez de marcar una casilla distinta por sorpresa.
            publishWidgetSnapshot()
            return
        }

        goals[goalIndex].deposits.append(
            Deposit(
                type: .cell,
                idx: nextIndex,
                amount: goals[goalIndex].amounts[nextIndex],
                date: Date()
            )
        )
        goals[goalIndex].updatedAt = Date()
        rebalancePendingCells(of: &goals[goalIndex])
        defaults?.set(actionID, forKey: AhorroWidgetData.lastProcessedActionIDKey)
        processDueRecurringDeposits()
    }

    private func update(_ goal: Goal, action: (inout Goal) -> Void) {
        guard let index = goals.firstIndex(where: { $0.id == goal.id }) else { return }
        action(&goals[index])
        goals[index].updatedAt = Date()
        rebalancePendingCells(of: &goals[index])
        processDueRecurringDeposits()
    }

    /// Hace que la suma de las casillas pendientes sea exactamente el dinero
    /// que falta. En una tabla secuencial la reconstruye desde 1, 2, 3…;
    /// nunca usa como referencia los importes que ya se redujeron a cero.
    /// Las casillas marcadas no se alteran en ningún caso.
    private func rebalancePendingCells(of goal: inout Goal) {
        let remaining = max(0, goal.target - goal.saved)
        var pendingIndices = goal.amounts.indices.filter { !goal.isCellDone($0) }

        guard !pendingIndices.isEmpty else { return }
        guard remaining > 0 else {
            for index in pendingIndices { goal.amounts[index] = 0 }
            return
        }

        let recalculatedAmounts: [Double]
        switch goal.tableStyle {
        case .sequential:
            recalculatedAmounts = sequentialPendingAmounts(total: remaining)
        case .pattern:
            let count = min(pendingIndices.count, max(1, Int(remaining.rounded(.up))))
            recalculatedAmounts = patternedPendingAmounts(total: remaining, count: count)
        }

        // Una meta puede necesitar más casillas activas que las que quedaron
        // libres tras marcar varias. Agregamos solo nuevas casillas pendientes;
        // los índices y los importes de las casillas ya marcadas se preservan.
        if pendingIndices.count < recalculatedAmounts.count {
            let missing = recalculatedAmounts.count - pendingIndices.count
            let firstNewIndex = goal.amounts.count
            goal.amounts.append(contentsOf: Array(repeating: 0, count: missing))
            pendingIndices.append(contentsOf: firstNewIndex..<(firstNewIndex + missing))
        }

        for (offset, index) in pendingIndices.enumerated() {
            goal.amounts[index] = offset < recalculatedAmounts.count ? recalculatedAmounts[offset] : 0
        }
    }

    /// Reconstruye la secuencia sin inflar la última casilla. El resto queda
    /// como una casilla separada, por lo que nunca revive valores grandes como
    /// $69 después de registrar o eliminar un depósito manual.
    private func sequentialPendingAmounts(total: Double) -> [Double] {
        TableGenerator.sequential(target: total)
    }

    /// Mantiene el estilo variado sin conservar pesos deteriorados de un
    /// cálculo previo. La distribución se hace desde el patrón base cada vez.
    private func patternedPendingAmounts(total: Double, count: Int) -> [Double] {
        guard count > 0, total > 0 else { return [] }
        let multipliers: [Double] = [0.5, 1, 0.25, 1, 0.5, 1, 0.75, 1, 0.75, 1]
        let weights = (0..<count).map { multipliers[$0 % multipliers.count] }
        let weightTotal = weights.reduce(0, +)
        let scale = total.rounded() == total ? 1.0 : 100.0
        let totalUnits = Int((total * scale).rounded())
        let ideal = weights.map { Double(totalUnits) * $0 / weightTotal }
        var units = ideal.map { Int($0.rounded(.down)) }
        var remainingUnits = totalUnits - units.reduce(0, +)
        let order = ideal.indices.sorted {
            let left = ideal[$0] - Double(units[$0])
            let right = ideal[$1] - Double(units[$1])
            return left == right ? $0 < $1 : left > right
        }
        var cursor = 0
        while remainingUnits > 0 {
            units[order[cursor % order.count]] += 1
            remainingUnits -= 1
            cursor += 1
        }
        return units.map { Double($0) / scale }
    }

    private func normalizedNote(_ note: String) -> String? {
        let trimmed = note.trimmingCharacters(in: .whitespacesAndNewlines)
        return trimmed.isEmpty ? nil : trimmed
    }

    private func refreshSmartReminder() {
        let currentGoals = goals
        Task { @MainActor in
            await AppSettings.shared.refreshSmartReminder(for: currentGoals)
        }
    }

#if CLOUDKIT_SYNC
    private func scheduleCloudSync() {
        guard AppSettings.iCloudSyncAvailable, AppSettings.shared.iCloudEnabled else { return }
        syncWithICloud()
    }

    private func applyCloudSnapshot(_ remoteSnapshot: AhorroCloudSnapshot) {
        // Vuelve a combinar contra el estado actual por si se marcó una
        // casilla mientras CloudKit estaba respondiendo.
        let currentSnapshot = AhorroCloudSnapshot(goals: goals, tombstones: cloudTombstones)
        let resolved = AhorroCloudSnapshot.merged(currentSnapshot, remoteSnapshot)
        let shouldUploadAgain = resolved != remoteSnapshot

        isApplyingCloudSnapshot = true
        if goals != resolved.goals {
            goals = resolved.goals
        }
        cloudTombstones = resolved.tombstones
        saveCloudTombstones()
        isApplyingCloudSnapshot = false
        cloudSyncStatus = .synced(Date())

        if shouldUploadAgain {
            syncWithICloud()
        }
    }

    private func loadCloudTombstones() {
        guard let data = UserDefaults.standard.data(forKey: cloudTombstonesKey) else { return }
        let decoder = JSONDecoder()
        decoder.dateDecodingStrategy = .iso8601
        cloudTombstones = (try? decoder.decode(AhorroCloudTombstones.self, from: data)) ?? .init()
    }

    private func saveCloudTombstones() {
        let encoder = JSONEncoder()
        encoder.dateEncodingStrategy = .iso8601
        if let data = try? encoder.encode(cloudTombstones) {
            UserDefaults.standard.set(data, forKey: cloudTombstonesKey)
        }
    }
#endif
}

func fmt(_ value: Double, currency: AppCurrency) -> String {
    currency.formatted(value)
}

let dateFormatter: DateFormatter = {
    let formatter = DateFormatter()
    formatter.dateFormat = "d MMM · HH:mm"
    formatter.locale = Locale(identifier: "es_EC")
    return formatter
}()

/// Claves compartidas entre Ahorro y su extensión de widget.
///
/// El widget publica una acción con `pendingAction = markNextCell` y un UUID
/// nuevo en `pendingActionID`; la app la consume mediante
/// `Store.processPendingWidgetAction()` al abrirse o volver a primer plano.
enum AhorroWidgetData {
    static let appGroup = "group.com.personal.Ahorro"
    static let kind = "AhorroWidget"
    static let hasGoalKey = "widget.hasGoal"
    static let nameKey = "widget.goalName"
    static let savedKey = "widget.saved"
    static let targetKey = "widget.target"
    static let progressKey = "widget.progress"
    static let stepsRemainingKey = "widget.stepsRemaining"
    static let goalIDKey = "widget.goalID"
    static let nextCellIndexKey = "widget.nextCellIndex"
    static let nextCellAmountKey = "widget.nextCellAmount"
    static let canMarkNextCellKey = "widget.canMarkNextCell"
    static let pendingActionKey = "widget.pendingAction"
    static let pendingActionIDKey = "widget.pendingActionID"
    static let lastProcessedActionIDKey = "widget.lastProcessedActionID"
    static let markNextCellAction = "markNextCell"

    static func clearActionSnapshot(in defaults: UserDefaults?) {
        [goalIDKey, nextCellIndexKey, nextCellAmountKey, canMarkNextCellKey].forEach {
            defaults?.removeObject(forKey: $0)
        }
    }

    static func clearPendingAction(in defaults: UserDefaults?) {
        [pendingActionKey, pendingActionIDKey].forEach {
            defaults?.removeObject(forKey: $0)
        }
    }
}

@main
struct AhorroApp: App {
    @StateObject private var store = Store()
    @StateObject private var settings = AppSettings.shared
    @StateObject private var pro = ProStore()
    @StateObject private var shared = SharedGoalsStore()

    var body: some Scene {
        WindowGroup {
            AppSecurityRoot()
                .environmentObject(store)
                .environmentObject(settings)
                .environmentObject(pro)
                .environmentObject(shared)
                .preferredColorScheme(settings.appearance.colorScheme)
        }
    }
}

/// Añade una capa de privacidad por encima de toda la navegación sin recrear
/// las metas ni perder la pantalla en la que estaba el usuario.
private struct AppSecurityRoot: View {
    @EnvironmentObject private var store: Store
    @EnvironmentObject private var settings: AppSettings
    @Environment(\.scenePhase) private var scenePhase
    @State private var showingIntro = true

    var body: some View {
        ZStack {
            ContentView()
                // Al cambiar de tema se vuelve a dibujar todo con los colores nuevos.
                .id(settings.theme)
                .allowsHitTesting(!settings.isAppLocked)
                .accessibilityHidden(settings.isAppLocked)

            if settings.isAppLocked {
                FaceIDLockView()
                    .transition(.opacity)
                    .zIndex(1)
            }
        }
        .animation(.easeInOut(duration: 0.2), value: settings.isAppLocked)
        .sheet(isPresented: $settings.isSettingsPresented) {
            SettingsView()
                .id(settings.theme)
        }
        .fullScreenCover(isPresented: Binding(
            get: { !showingIntro && !settings.hasSeenOnboarding && store.goals.isEmpty },
            set: { if !$0 { settings.hasSeenOnboarding = true } }
        )) {
            OnboardingView { createGoal in
                settings.hasSeenOnboarding = true
                if createGoal {
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.45) {
                        settings.isNewGoalPresented = true
                    }
                }
            }
        }
        .overlay {
            if showingIntro {
                IntroAnimationView { showingIntro = false }
                    .transition(.opacity)
            }
        }
        .onAppear {
            store.processDueRecurringDeposits()
            store.processPendingWidgetAction()
            store.setCloudSyncEnabled(settings.iCloudEnabled)
            settings.handleScenePhase(.active)
        }
        .onChange(of: settings.iCloudEnabled) { _, enabled in
            store.setCloudSyncEnabled(enabled)
        }
        .onChange(of: scenePhase) { _, phase in
            if phase == .active {
                store.processDueRecurringDeposits()
                store.processPendingWidgetAction()
                if settings.iCloudEnabled { store.syncWithICloud() }
            }
            settings.handleScenePhase(phase)
        }
    }
}

private struct FaceIDLockView: View {
    @EnvironmentObject private var settings: AppSettings

    var body: some View {
        ZStack {
            Color.bg
                .ignoresSafeArea()

            VStack(spacing: 18) {
                Image(systemName: "faceid")
                    .font(.system(size: 42, weight: .medium))
                    .foregroundColor(.accentStrong)
                    .frame(width: 82, height: 82)
                    .background(Color.surface)
                    .clipShape(RoundedRectangle(cornerRadius: 25))
                    .overlay(RoundedRectangle(cornerRadius: 25).stroke(Color.borderC))

                Text("Ahorro protegido")
                    .font(.system(size: 25, weight: .bold, design: .rounded))
                    .foregroundColor(.textC)

                Text("Usa \(settings.biometricDisplayName) para continuar.")
                    .font(.system(size: 15, design: .rounded))
                    .foregroundColor(.mutedC)
                    .multilineTextAlignment(.center)

                if let lockMessage = settings.lockMessage {
                    Text(lockMessage)
                        .font(.footnote)
                        .foregroundColor(.mutedC)
                        .multilineTextAlignment(.center)
                        .padding(.top, 2)
                }

                Button {
                    Task { await settings.authenticateToUnlock() }
                } label: {
                    HStack(spacing: 8) {
                        if settings.isAuthenticating {
                            ProgressView()
                                .tint(Color.onAccent)
                        } else {
                            Image(systemName: "faceid")
                        }
                        Text(settings.isAuthenticating ? "Verificando…" : "Desbloquear con \(settings.biometricDisplayName)")
                    }
                    .font(.system(size: 15, weight: .semibold, design: .rounded))
                    .foregroundColor(Color.onAccent)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 14)
                    .background(Color.accentC)
                    .clipShape(RoundedRectangle(cornerRadius: 14))
                }
                .disabled(settings.isAuthenticating)
                .padding(.top, 8)
                .accessibilityLabel("Desbloquear Ahorro con \(settings.biometricDisplayName)")
            }
            .frame(maxWidth: 330)
            .padding(28)
            .background(Color.surface)
            .clipShape(RoundedRectangle(cornerRadius: 28))
            .overlay(RoundedRectangle(cornerRadius: 28).stroke(Color.borderC))
            .padding(24)
        }
        .accessibilityAddTraits(.isModal)
    }
}

// MARK: - Pantalla principal

enum HomeRoute: Hashable {
    case badges
    case pro
    case sharedGoal(String)
}

struct ContentView: View {
    @EnvironmentObject private var store: Store
    @EnvironmentObject private var settings: AppSettings
    @EnvironmentObject private var shared: SharedGoalsStore
    @State private var categoryFilter: GoalCategory?
    @State private var showingArchived = false

    private var activeGoals: [Goal] { store.goals.filter { !$0.archived } }
    private var archivedGoals: [Goal] { store.goals.filter(\.archived) }
    private var totalSaved: Double { activeGoals.reduce(0) { $0 + $1.saved } }
    private var totalTarget: Double { activeGoals.reduce(0) { $0 + $1.target } }
    private var categories: [GoalCategory] {
        let used = Set(activeGoals.map(\.goalCategory))
        return GoalCategory.allCases.filter { used.contains($0) }
    }
    private var visibleGoals: [Goal] {
        guard let categoryFilter else { return activeGoals }
        return activeGoals.filter { $0.goalCategory == categoryFilter }
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 18) {
                    header
                    if activeGoals.isEmpty {
                        HeroEmpty()
                    } else {
                        LiveCounterCard(saved: totalSaved, target: totalTarget, goalCount: activeGoals.count)
                    }
                    newGoalButton
                    if !activeGoals.isEmpty {
                        HStack(alignment: .firstTextBaseline) {
                            Text("Mis metas")
                                .font(.system(size: 20, weight: .bold, design: .rounded))
                                .foregroundColor(.textC)
                            Spacer()
                            Text("\(activeGoals.count) meta\(activeGoals.count == 1 ? "" : "s")")
                                .font(.system(size: 13, design: .rounded))
                                .foregroundColor(.mutedC)
                        }
                        .padding(.horizontal, 4)
                        .padding(.top, 4)
                        if categories.count > 1 {
                            CategoryFilterRow(categories: categories, selection: $categoryFilter)
                        }
                        ForEach(visibleGoals) { goal in
                            NavigationLink(value: goal.id) { GoalCard(goal: goal) }
                                .buttonStyle(.plain)
                        }
                    }
                    HomeSharedSection()
                    if !archivedGoals.isEmpty {
                        Button {
                            withAnimation(.snappy) { showingArchived.toggle() }
                        } label: {
                            HStack {
                                Image(systemName: "archivebox")
                                Text("Archivadas (\(archivedGoals.count))")
                                Spacer()
                                Image(systemName: showingArchived ? "chevron.up" : "chevron.down")
                                    .font(.system(size: 12, weight: .bold))
                            }
                            .font(.system(size: 15, weight: .semibold, design: .rounded))
                            .foregroundColor(.mutedC)
                            .padding(.horizontal, 6)
                            .padding(.vertical, 8)
                        }
                        .buttonStyle(.plain)
                        if showingArchived {
                            ForEach(archivedGoals) { goal in
                                NavigationLink(value: goal.id) { GoalCard(goal: goal).opacity(0.7) }
                                    .buttonStyle(.plain)
                            }
                        }
                    }
                    Text("Desarrollado por A.T.")
                        .font(.system(size: 12, design: .rounded))
                        .foregroundColor(.mutedC2)
                        .frame(maxWidth: .infinity)
                        .padding(.top, 8)
                }
                .padding(.horizontal, 18)
                .padding(.top, 8)
                .padding(.bottom, 24)
            }
            .background(Color.bg.ignoresSafeArea())
            .safeAreaInset(edge: .bottom, spacing: 0) {
                HomeBottomBar(
                    onNew: { settings.isNewGoalPresented = true },
                    onSettings: { settings.isSettingsPresented = true }
                )
            }
            .toolbar(.hidden, for: .navigationBar)
            .onAppear { shared.startPolling() }
            .navigationDestination(for: UUID.self) { id in
                if let goal = store.goals.first(where: { $0.id == id }) { GoalDetailView(goalID: goal.id) }
            }
            .navigationDestination(for: HomeRoute.self) { route in
                switch route {
                case .badges: BadgesView()
                case .pro: ProView()
                case .sharedGoal(let id): SharedGoalDetailView(goalID: id)
                }
            }
            .sheet(isPresented: $settings.isNewGoalPresented) { GoalWizardView() }
        }
        .tint(.accentStrong)
    }

    private var header: some View {
        HStack(alignment: .top) {
            VStack(alignment: .leading, spacing: 0) {
                Text("Ahorro")
                    .font(.system(size: 30, weight: .bold, design: .rounded))
                    .foregroundColor(.textC)
                Text("de a poquito")
                    .font(.system(size: 30, weight: .bold, design: .rounded))
                    .foregroundColor(.accentStrong)
            }
            Spacer()
            Button { settings.isSettingsPresented = true } label: {
                Image(systemName: "gearshape")
                    .font(.system(size: 19, weight: .semibold))
                    .foregroundColor(.textC)
                    .frame(width: 46, height: 46)
                    .background(Color.chipC)
                    .clipShape(Circle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Ajustes")
        }
        .padding(.horizontal, 2)
    }

    private var newGoalButton: some View {
        Button { settings.isNewGoalPresented = true } label: {
            HStack(spacing: 14) {
                Image(systemName: "plus")
                    .font(.system(size: 18, weight: .medium))
                    .foregroundColor(.textC)
                Text("Crear una meta nueva")
                    .font(.system(size: 17, weight: .medium, design: .rounded))
                    .foregroundColor(.textC)
                Spacer()
                Image(systemName: "arrow.right")
                    .font(.system(size: 15, weight: .bold))
                    .foregroundColor(Color(uiColor: AppTheme.current.palette(dark: true).accentStrong))
                    .frame(width: 42, height: 42)
                    .background(Color.inkC)
                    .clipShape(Circle())
            }
            .padding(.leading, 20)
            .padding(.trailing, 8)
            .padding(.vertical, 8)
            .background(Color.surface)
            .clipShape(Capsule())
            .overlay(Capsule().stroke(Color.borderC))
        }
        .buttonStyle(.plain)
    }

}

/// Portada de Inicio cuando todavía no hay metas.
struct HeroEmpty: View {
    var body: some View {
        HStack(alignment: .center) {
            Text("Este año voy a lograr \(Text("algo increíble").foregroundColor(.accentStrong))")
                .foregroundColor(.textC)
                .font(.system(size: 32, weight: .bold, design: .rounded))
            Spacer(minLength: 8)
            CoinStack()
                .frame(width: 96, height: 110)
        }
        .padding(.vertical, 18)
    }
}

/// Pila de monedas decorativa.
private struct CoinStack: View {
    var body: some View {
        VStack(spacing: -10) {
            ForEach(0..<4, id: \.self) { index in
                Capsule()
                    .fill(LinearGradient(colors: [Color(hex: "F6CF5B"), Color(hex: "D99C22")],
                                         startPoint: .top, endPoint: .bottom))
                    .overlay(Capsule().stroke(Color(hex: "B9831C").opacity(0.5), lineWidth: 1))
                    .frame(width: 70 + CGFloat(index) * 6, height: 22)
            }
        }
        .accessibilityHidden(true)
    }
}

/// Barra inferior de Inicio, en el color fuerte del tema (como en Android).
struct HomeBottomBar: View {
    let onNew: () -> Void
    let onSettings: () -> Void

    var body: some View {
        HStack(spacing: 0) {
            item("house.fill", "Inicio", selected: true) { }
            item("plus", "Nueva", action: onNew)
            NavigationLink(value: HomeRoute.badges) { label("medal", "Logros", selected: false) }
                .buttonStyle(.plain)
            NavigationLink(value: HomeRoute.pro) { label("star", "Pro", selected: false) }
                .buttonStyle(.plain)
            item("gearshape", "Ajustes", action: onSettings)
        }
        .padding(.top, 10)
        .padding(.bottom, 4)
        .background(Color.inkC.ignoresSafeArea(edges: .bottom))
        .inkSurface()
    }

    private func item(_ symbol: String, _ title: String, selected: Bool = false,
                      action: @escaping () -> Void) -> some View {
        Button(action: action) { label(symbol, title, selected: selected) }
            .buttonStyle(.plain)
    }

    private func label(_ symbol: String, _ title: String, selected: Bool) -> some View {
        VStack(spacing: 4) {
            Image(systemName: symbol)
                .font(.system(size: 19, weight: .semibold))
            Text(title)
                .font(.system(size: 12, weight: .medium, design: .rounded))
        }
        .foregroundColor(selected ? .accentStrong : .mutedC)
        .frame(maxWidth: .infinity)
        .contentShape(Rectangle())
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

/// Contador grande del inicio, en el color fuerte del tema (como en Android).
struct LiveCounterCard: View {
    @EnvironmentObject private var settings: AppSettings
    let saved: Double
    let target: Double
    let goalCount: Int

    private var progress: Double { target > 0 ? min(1, saved / target) : 0 }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(alignment: .top) {
                HStack(spacing: 8) {
                    Circle().fill(Color.accentC).frame(width: 7, height: 7)
                    Text("TU AHORRO, EN VIVO")
                        .font(.system(size: 12, weight: .bold, design: .rounded))
                        .tracking(1.3)
                        .foregroundColor(.mutedC)
                }
                .padding(.top, 4)
                Spacer()
                CoinView()
            }
            Text(fmt(saved, currency: settings.currency))
                .font(.system(size: 46, weight: .bold, design: .rounded))
                .foregroundColor(.textC)
                .minimumScaleFactor(0.6)
                .lineLimit(1)
                .contentTransition(.numericText())
                .padding(.top, -16)
            Text(goalCount == 0
                 ? "Crea una meta para empezar a contar"
                 : "de \(fmt(target, currency: settings.currency)) entre \(goalCount) meta\(goalCount == 1 ? "" : "s")")
                .font(.system(size: 15, design: .rounded))
                .foregroundColor(.mutedC)
            ProgressBar(progress: progress, tint: .accentC, track: .surface2)
                .padding(.top, 6)
            HStack {
                Text("\(Int((progress * 100).rounded())) % de tus metas")
                Spacer()
                Text("Faltan \(fmt(max(0, target - saved), currency: settings.currency)) en total")
            }
            .font(.system(size: 13, weight: .medium, design: .rounded))
            .foregroundColor(.mutedC)
        }
        .padding(20)
        .background(Color.inkC)
        .clipShape(RoundedRectangle(cornerRadius: 28))
        .inkSurface()
        .accessibilityElement(children: .combine)
    }
}

/// Moneda dorada decorativa del contador.
private struct CoinView: View {
    var body: some View {
        ZStack {
            Circle()
                .fill(LinearGradient(colors: [Color(hex: "F6CF5B"), Color(hex: "E0A92E")],
                                     startPoint: .topLeading, endPoint: .bottomTrailing))
            Circle()
                .stroke(Color(hex: "B9831C").opacity(0.55), lineWidth: 2)
                .padding(7)
        }
        .frame(width: 54, height: 54)
        .accessibilityHidden(true)
    }
}

struct GoalCard: View {
    @EnvironmentObject private var settings: AppSettings
    let goal: Goal

    private var totalCells: Int { goal.activeCellIndices.count }
    private var doneCells: Int { max(0, totalCells - goal.pendingCellCount) }

    var body: some View {
        HStack(spacing: 14) {
            GoalThumbnail(goal: goal, size: 76)
            VStack(alignment: .leading, spacing: 3) {
                Text(goal.name)
                    .font(.system(size: 17, weight: .semibold, design: .rounded))
                    .foregroundColor(.textC)
                    .lineLimit(1)
                Text("\(doneCells) de \(totalCells) casillas")
                    .font(.system(size: 13, design: .rounded))
                    .foregroundColor(.mutedC)
                Text("\(fmt(goal.saved, currency: settings.currency)) de \(fmt(goal.target, currency: settings.currency))")
                    .font(.system(size: 15, weight: .semibold, design: .rounded))
                    .foregroundColor(.textC)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
                Text(goal.remaining > 0 ? "Faltan \(fmt(goal.remaining, currency: settings.currency))" : "¡Meta cumplida!")
                    .font(.system(size: 13, weight: .semibold, design: .rounded))
                    .foregroundColor(.accentStrong)
            }
            Spacer(minLength: 4)
            ProgressRing(progress: goal.progress, size: 52)
        }
        .padding(12)
        .padding(.trailing, 6)
        .background(Color.surface)
        .clipShape(RoundedRectangle(cornerRadius: 22))
        .overlay(RoundedRectangle(cornerRadius: 22).stroke(Color.borderC))
    }
}

/// Miniatura cuadrada de la portada de una meta.
struct GoalThumbnail: View {
    let goal: Goal
    var size: CGFloat = 76

    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: size * 0.22)
                .fill(goal.resolvedGoalTheme.gradient)
            if let image = goal.resolvedGoalCoverImage {
                Image(uiImage: image)
                    .resizable()
                    .scaledToFill()
            } else {
                Image(systemName: goal.resolvedGoalIconName)
                    .font(.system(size: size * 0.38, weight: .semibold))
                    .foregroundColor(.white)
            }
        }
        .frame(width: size, height: size)
        .clipShape(RoundedRectangle(cornerRadius: size * 0.22))
        .accessibilityHidden(true)
    }
}

/// Anillo de avance con el porcentaje al centro.
struct ProgressRing: View {
    let progress: Double
    var size: CGFloat = 52

    var body: some View {
        ZStack {
            Circle().stroke(Color.chipC, lineWidth: 5)
            Circle()
                .trim(from: 0, to: min(max(progress, 0), 1))
                .stroke(Color.accentC, style: StrokeStyle(lineWidth: 5, lineCap: .round))
                .rotationEffect(.degrees(-90))
            Text("\(Int((progress * 100).rounded()))%")
                .font(.system(size: size * 0.23, weight: .semibold, design: .rounded))
                .foregroundColor(.textC)
        }
        .frame(width: size, height: size)
    }
}

struct ProgressBar: View {
    let progress: Double
    var tint: Color = .accentC
    var track: Color = .borderC

    var body: some View {
        GeometryReader { geometry in
            ZStack(alignment: .leading) {
                Capsule().fill(track)
                Capsule().fill(tint).frame(width: geometry.size.width * min(max(progress, 0), 1))
            }
        }
        .frame(height: 7)
    }
}

// MARK: - Detalle de meta

enum GoalDetailTab: String, CaseIterable, Identifiable {
    case cells = "Casillas"
    case progress = "Avance"
    case plan = "Plan"
    case history = "Historial"

    var id: String { rawValue }
}

struct GoalDetailView: View {
    @EnvironmentObject private var store: Store
    @EnvironmentObject private var settings: AppSettings
    let goalID: UUID
    @State private var tab: GoalDetailTab = .cells
    @State private var showingDeposit = false
    @State private var showingRename = false
    @State private var showingAllCells = false
    @State private var showingResetConfirmation = false
    @State private var showingDeleteConfirmation = false
    @State private var showingDeadlineEditor = false
    @State private var showingAppearanceEditor = false
    @State private var showingTargetEditor = false
    @State private var showingMotivationEditor = false
    @State private var showingCategory = false
    @State private var showingWithdraw = false
    @State private var editingDeposit: Deposit?
    @State private var pdfReport: PDFReport?
    @State private var exportError: String?

    private let compactCellLimit = 24

    private var goal: Goal? { store.goals.first { $0.id == goalID } }

    var body: some View {
        Group {
            if let goal {
                ScrollView {
                    VStack(alignment: .leading, spacing: 0) {
                        header(goal)
                            .padding(.horizontal, 20)
                            .padding(.bottom, 22)

                        inkSheet(goal)
                    }
                }
                .background {
                    VStack(spacing: 0) {
                        Color.bg
                        Color.inkC
                    }
                    .ignoresSafeArea()
                }
                .overlay(alignment: .bottom) { markNextBar(goal) }
                .navigationTitle(goal.name)
                .navigationBarTitleDisplayMode(.large)
                .toolbar {
                    ToolbarItemGroup(placement: .navigationBarTrailing) {
                        Button { export(goal) } label: { Image(systemName: "doc.richtext") }
                        Menu {
                            Button { showingRename = true } label: {
                                Label("Cambiar nombre", systemImage: "pencil")
                            }
                            Button { showingDeadlineEditor = true } label: {
                                Label("Fecha límite", systemImage: "calendar")
                            }
                            Button { showingTargetEditor = true } label: {
                                Label("Recalcular tabla", systemImage: "arrow.triangle.2.circlepath")
                            }
                            Button { showingMotivationEditor = true } label: {
                                Label("Motivo de ahorro", systemImage: "quote.bubble")
                            }
                            Button { showingAppearanceEditor = true } label: {
                                Label("Personalizar meta", systemImage: "paintpalette")
                            }
                            Button { showingCategory = true } label: {
                                Label("Categoría", systemImage: "tag")
                            }
                            Button { showingWithdraw = true } label: {
                                Label("Retirar dinero", systemImage: "arrow.down.circle")
                            }
                            .disabled(goal.saved <= 0)
                            Button { store.setArchived(goal, !goal.archived) } label: {
                                Label(goal.archived ? "Desarchivar" : "Archivar meta",
                                      systemImage: goal.archived ? "tray.and.arrow.up" : "archivebox")
                            }
                            Divider()
                            Button { showingResetConfirmation = true } label: {
                                Label("Reiniciar progreso", systemImage: "arrow.counterclockwise")
                            }
                            Button(role: .destructive) { showingDeleteConfirmation = true } label: {
                                Label("Eliminar meta", systemImage: "trash")
                            }
                        } label: {
                            Image(systemName: "ellipsis.circle")
                        }
                    }
                }
                .sheet(isPresented: $showingDeposit) { DepositSheet(goal: goal) }
                .sheet(isPresented: $showingRename) { RenameSheet(goal: goal) }
                .sheet(isPresented: $showingDeadlineEditor) { DeadlineEditorSheet(goal: goal) }
                .sheet(isPresented: $showingAppearanceEditor) { GoalAppearanceEditorSheet(goal: goal) }
                .sheet(isPresented: $showingTargetEditor) { GoalTargetEditorSheet(goal: goal) }
                .sheet(isPresented: $showingMotivationEditor) { GoalMotivationEditorSheet(goal: goal) }
                .sheet(isPresented: $showingCategory) { GoalCategorySheet(goal: goal) }
                .sheet(isPresented: $showingWithdraw) { WithdrawSheet(goal: goal) }
                .sheet(item: $editingDeposit) { deposit in
                    EditManualDepositSheet(goal: goal, deposit: deposit)
                }
                .sheet(item: $pdfReport) { report in PDFPreviewSheet(url: report.url) }
                .alert("No se pudo exportar el PDF", isPresented: Binding(
                    get: { exportError != nil },
                    set: { if !$0 { exportError = nil } }
                )) {
                    Button("Aceptar", role: .cancel) { exportError = nil }
                } message: {
                    Text(exportError ?? "Inténtalo de nuevo.")
                }
                .alert("¿Reiniciar progreso?", isPresented: $showingResetConfirmation) {
                    Button("Cancelar", role: .cancel) { }
                    Button("Reiniciar", role: .destructive) {
                        store.resetProgress(goal)
                    }
                } message: {
                    Text("Se eliminarán todos los depósitos registrados de esta meta.")
                }
                .alert("¿Eliminar meta?", isPresented: $showingDeleteConfirmation) {
                    Button("Cancelar", role: .cancel) { }
                    Button("Eliminar", role: .destructive) {
                        store.deleteGoal(goal)
                    }
                } message: {
                    Text("Esta acción no se puede deshacer.")
                }
            } else {
                Text("Meta no encontrada").foregroundColor(.mutedC)
            }
        }
    }

    // MARK: Cabecera (fondo crema)

    private func header(_ goal: Goal) -> some View {
        let total = goal.activeCellIndices.count
        let done = max(0, total - goal.pendingCellCount)
        return VStack(alignment: .leading, spacing: 14) {
            VStack(alignment: .leading, spacing: 3) {
                Text("\(fmt(goal.saved, currency: settings.currency)) de \(fmt(goal.target, currency: settings.currency))")
                    .font(.system(size: 16, design: .rounded))
                    .foregroundColor(.mutedC)
                if let motivation = goal.motivation?.trimmingCharacters(in: .whitespacesAndNewlines),
                   !motivation.isEmpty {
                    Text("“\(motivation)”")
                        .font(.system(size: 14, design: .rounded))
                        .foregroundColor(.mutedC)
                        .lineLimit(2)
                }
            }
            HStack(spacing: 18) {
                Button { showingAppearanceEditor = true } label: {
                    GoalThumbnail(goal: goal, size: 104)
                        .clipShape(Circle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Personalizar portada")

                VStack(alignment: .leading, spacing: 4) {
                    Text("\(Int((goal.progress * 100).rounded())) %")
                        .font(.system(size: 44, weight: .bold, design: .rounded))
                        .foregroundColor(.textC)
                        .contentTransition(.numericText())
                    Text(goal.remaining > 0 ? "Faltan \(fmt(goal.remaining, currency: settings.currency))" : "¡Meta cumplida!")
                        .font(.system(size: 16, weight: .semibold, design: .rounded))
                        .foregroundColor(.accentStrong)
                    Text("\(done)/\(total) casillas")
                        .font(.system(size: 13, design: .rounded))
                        .foregroundColor(.mutedC)
                }
            }
        }
    }

    // MARK: Hoja de color tinta

    private func inkSheet(_ goal: Goal) -> some View {
        VStack(alignment: .leading, spacing: 16) {
            Capsule()
                .fill(Color.mutedC2)
                .frame(width: 40, height: 4)
                .frame(maxWidth: .infinity)
                .padding(.top, 10)

            DetailTabBar(selection: $tab)

            Group {
                switch tab {
                case .cells:
                    cellsTab(goal)
                case .progress:
                    VStack(spacing: 16) {
                        GoalMilestonesCard(goal: goal)
                        GoalProgressChart(goal: goal)
                        SavingsCalendarView(goal: goal)
                    }
                case .plan:
                    VStack(spacing: 16) {
                        GoalDeadlinePaceCard(goal: goal) {
                            showingDeadlineEditor = true
                        }
                        SavingsSimulatorCard(goal: goal)
                        RecurringDepositsSection(goal: goal)
                            .padding(16)
                            .background(Color.surface)
                            .clipShape(RoundedRectangle(cornerRadius: 22))
                    }
                case .history:
                    historyCard(goal)
                }
            }
            .padding(.horizontal, 16)
        }
        .padding(.bottom, 130)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(
            UnevenRoundedRectangle(topLeadingRadius: 30, topTrailingRadius: 30)
                .fill(Color.inkC)
        )
        .inkSurface()
    }

    private func cellsTab(_ goal: Goal) -> some View {
        let total = goal.activeCellIndices.count
        let done = max(0, total - goal.pendingCellCount)
        return VStack(spacing: 16) {
            VStack(alignment: .leading, spacing: 12) {
                QuickDepositRow(goal: goal)
                Button { showingDeposit = true } label: {
                    HStack(spacing: 8) {
                        Image(systemName: "square.and.pencil")
                        Text("Depósito manual")
                    }
                    .font(.system(size: 15, weight: .semibold, design: .rounded))
                    .foregroundColor(.textC)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 13)
                    .overlay(Capsule().stroke(Color.borderC, lineWidth: 1.5))
                }
                .buttonStyle(.plain)
                Text("Se suma a tu progreso sin marcar una casilla.")
                    .font(.system(size: 13, design: .rounded))
                    .foregroundColor(.mutedC)
            }
            .padding(18)
            .background(Color.surface)
            .clipShape(RoundedRectangle(cornerRadius: 22))

            VStack(alignment: .leading, spacing: 12) {
                HStack {
                    Text("CASILLAS")
                        .font(.caption.weight(.bold))
                        .tracking(1.2)
                        .foregroundColor(.mutedC)
                    Spacer()
                    Text("\(done)/\(total)")
                        .font(.system(size: 14, weight: .semibold, design: .rounded))
                        .foregroundColor(.textC)
                }
                Text("Toca una casilla para marcarla o desmarcarla.")
                    .font(.system(size: 13, design: .rounded))
                    .foregroundColor(.mutedC)

                LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 9), count: 4), spacing: 9) {
                    ForEach(visibleCellIndices(for: goal), id: \.self) { index in
                        CellView(
                            amount: goal.amounts[index],
                            done: goal.isCellDone(index)
                        ) {
                            withAnimation(.spring(response: 0.3, dampingFraction: 0.7)) {
                                store.toggleCell(goal, index: index)
                            }
                        }
                    }
                }

                if goal.activeCellIndices.count > compactCellLimit {
                    Button {
                        withAnimation(.easeInOut(duration: 0.25)) {
                            showingAllCells.toggle()
                        }
                    } label: {
                        HStack(spacing: 8) {
                            Text(cellToggleTitle(for: goal))
                                .font(.system(size: 14, weight: .semibold, design: .rounded))
                            Image(systemName: showingAllCells ? "chevron.up" : "chevron.down")
                                .font(.system(size: 12, weight: .bold))
                        }
                        .foregroundColor(.accentStrong)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 12)
                        .background(Color.surface2)
                        .clipShape(Capsule())
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(showingAllCells ? "Mostrar menos casillas" : "Ver más casillas")
                }
            }
            .padding(18)
            .background(Color.surface)
            .clipShape(RoundedRectangle(cornerRadius: 22))
        }
    }

    // MARK: Botón «Marcar siguiente»

    private func nextCellIndex(_ goal: Goal) -> Int? {
        goal.activeCellIndices.first { !goal.isCellDone($0) && goal.amounts[$0] > 0.000_001 }
    }

    @ViewBuilder
    private func markNextBar(_ goal: Goal) -> some View {
        if let next = nextCellIndex(goal) {
            Button {
                withAnimation(.spring(response: 0.3, dampingFraction: 0.7)) {
                    store.toggleCell(goal, index: next)
                }
            } label: {
                HStack(spacing: 12) {
                    Text("\(goal.pendingCellCount)")
                        .font(.system(size: 15, weight: .bold, design: .rounded))
                        .foregroundColor(.white)
                        .frame(width: 40, height: 40)
                        .background(Color.black.opacity(0.78))
                        .clipShape(Circle())
                    Text("Marcar siguiente · \(fmt(goal.amounts[next], currency: settings.currency))")
                        .font(.system(size: 17, weight: .bold, design: .rounded))
                        .foregroundColor(.onAccent)
                        .lineLimit(1)
                        .minimumScaleFactor(0.8)
                    Spacer()
                    Image(systemName: "arrow.right")
                        .font(.system(size: 15, weight: .bold))
                        .foregroundColor(.white)
                        .frame(width: 40, height: 40)
                        .background(Color.black.opacity(0.78))
                        .clipShape(Circle())
                }
                .padding(7)
                .background(Color.accentC)
                .clipShape(Capsule())
                .shadow(color: .black.opacity(0.25), radius: 14, y: 6)
            }
            .buttonStyle(.plain)
            .padding(.horizontal, 18)
            .padding(.bottom, 10)
            .accessibilityLabel("Marcar la siguiente casilla de \(fmt(goal.amounts[next], currency: settings.currency))")
        }
    }

    private func visibleCellIndices(for goal: Goal) -> [Int] {
        Array(goal.activeCellIndices.prefix(showingAllCells ? goal.activeCellIndices.count : compactCellLimit))
    }

    private func cellToggleTitle(for goal: Goal) -> String {
        guard !showingAllCells else { return "Mostrar menos" }
        let remainingCells = goal.activeCellIndices.count - compactCellLimit
        return "Ver \(remainingCells) casilla\(remainingCells == 1 ? "" : "s") más"
    }

    // MARK: Historial agrupado por día

    private struct DayGroup: Identifiable {
        let day: Date
        let deposits: [Deposit]
        var id: Date { day }
        var total: Double { deposits.reduce(0) { $0 + $1.amount } }
    }

    private func dayGroups(_ goal: Goal) -> [DayGroup] {
        let calendar = Calendar.current
        let grouped = Dictionary(grouping: goal.deposits) { calendar.startOfDay(for: $0.date) }
        return grouped
            .map { DayGroup(day: $0.key, deposits: $0.value.sorted { $0.date > $1.date }) }
            .sorted { $0.day > $1.day }
    }

    private func dayTitle(_ day: Date) -> String {
        let calendar = Calendar.current
        if calendar.isDateInToday(day) { return "Hoy" }
        if calendar.isDateInYesterday(day) { return "Ayer" }
        return dayHeaderFormatter.string(from: day)
    }

    private func historyCard(_ goal: Goal) -> some View {
        VStack(alignment: .leading, spacing: 14) {
            Text("HISTORIAL DE DEPÓSITOS")
                .font(.caption.weight(.bold))
                .tracking(1.2)
                .foregroundColor(.mutedC)

            if goal.deposits.isEmpty {
                Text("Todavía no hay movimientos registrados.")
                    .font(.footnote).foregroundColor(.mutedC)
            } else {
                ForEach(dayGroups(goal)) { group in
                    VStack(alignment: .leading, spacing: 4) {
                        HStack {
                            Text(dayTitle(group.day))
                                .font(.system(size: 15, weight: .semibold, design: .rounded))
                                .foregroundColor(.mutedC)
                            Spacer()
                            Text(group.total < 0
                                 ? "−\(fmt(-group.total, currency: settings.currency))"
                                 : "+\(fmt(group.total, currency: settings.currency))")
                                .font(.system(size: 15, weight: .semibold, design: .rounded))
                                .foregroundColor(.mutedC)
                        }
                        .padding(.top, 4)
                        ForEach(group.deposits) { deposit in
                            depositRow(goal, deposit)
                        }
                    }
                }
                Text("Mantén presionado un movimiento para editarlo o borrarlo.")
                    .font(.system(size: 12, design: .rounded))
                    .foregroundColor(.mutedC2)
            }
        }
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color.surface)
        .clipShape(RoundedRectangle(cornerRadius: 22))
    }

    private func depositRow(_ goal: Goal, _ deposit: Deposit) -> some View {
        HStack(spacing: 14) {
            Image(systemName: depositSymbol(deposit))
                .font(.system(size: 15, weight: .semibold))
                .foregroundColor(.accentC)
                .frame(width: 36, height: 36)
                .background(Color.chipC)
                .clipShape(Circle())
            VStack(alignment: .leading, spacing: 2) {
                Text(depositTitle(deposit))
                    .font(.system(size: 16, design: .rounded))
                    .foregroundColor(.textC)
                    .lineLimit(1)
                if let subtitle = depositSubtitle(deposit) {
                    Text(subtitle)
                        .font(.system(size: 13, design: .rounded))
                        .foregroundColor(.mutedC)
                        .lineLimit(1)
                }
            }
            Spacer()
            Text(deposit.amount < 0
                 ? "−\(fmt(-deposit.amount, currency: settings.currency))"
                 : "+\(fmt(deposit.amount, currency: settings.currency))")
                .font(.system(size: 16, weight: .semibold, design: .rounded))
                .foregroundColor(.textC)
        }
        .padding(.vertical, 6)
        .contentShape(Rectangle())
        .contextMenu {
            if deposit.type == .manual {
                Button { editingDeposit = deposit } label: {
                    Label("Editar", systemImage: "pencil")
                }
            }
            Button(role: .destructive) {
                if deposit.type == .manual {
                    store.deleteManualDeposit(goal, deposit: deposit)
                } else {
                    store.deleteDeposit(goal, deposit: deposit)
                }
            } label: {
                Label("Eliminar", systemImage: "trash")
            }
        }
    }

    private func depositSymbol(_ deposit: Deposit) -> String {
        switch deposit.type {
        case .cell: return "checkmark.circle.fill"
        case .recurring: return "repeat"
        case .withdrawal: return "arrow.down.circle"
        case .manual: return deposit.note == "Depósito rápido" ? "bolt.fill" : "square.and.pencil"
        }
    }

    private func depositTitle(_ deposit: Deposit) -> String {
        switch deposit.type {
        case .cell:
            if let idx = deposit.idx { return "Casilla \(idx + 1)" }
            return "Casilla marcada"
        case .manual:
            let note = deposit.note?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            return note.isEmpty ? "Depósito manual" : note
        case .recurring:
            return "Depósito programado"
        case .withdrawal:
            return "Retiro"
        }
    }

    private func depositSubtitle(_ deposit: Deposit) -> String? {
        switch deposit.type {
        case .cell:
            return "Casilla marcada"
        case .manual:
            return nil
        case .withdrawal:
            let note = deposit.note?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            return note.isEmpty ? nil : note
        case .recurring:
            let note = deposit.note?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            return note.isEmpty ? nil : note
        }
    }

    private func export(_ goal: Goal) {
        do {
            pdfReport = PDFReport(url: try SavingsPDFExporter.makeReport(goals: [goal], currency: settings.currency))
        } catch {
            exportError = error.localizedDescription
        }
    }
}

let dayHeaderFormatter: DateFormatter = {
    let formatter = DateFormatter()
    formatter.dateFormat = "d MMM yyyy"
    formatter.locale = Locale(identifier: "es_EC")
    return formatter
}()

/// Pestañas subrayadas de la hoja del detalle (Casillas, Avance, Plan, Historial).
struct DetailTabBar: View {
    @Binding var selection: GoalDetailTab
    @Namespace private var underline

    var body: some View {
        HStack(spacing: 0) {
            ForEach(GoalDetailTab.allCases) { tab in
                Button {
                    withAnimation(.snappy(duration: 0.25)) { selection = tab }
                } label: {
                    VStack(spacing: 9) {
                        Text(tab.rawValue)
                            .font(.system(size: 15, weight: .semibold, design: .rounded))
                            .foregroundColor(selection == tab ? .textC : .mutedC)
                        ZStack {
                            Rectangle().fill(Color.clear).frame(height: 3)
                            if selection == tab {
                                Capsule()
                                    .fill(Color.accentC)
                                    .frame(height: 3)
                                    .matchedGeometryEffect(id: "underline", in: underline)
                            }
                        }
                    }
                    .frame(maxWidth: .infinity)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(selection == tab ? .isSelected : [])
            }
        }
        .padding(.horizontal, 8)
    }
}

struct CellView: View {
    @EnvironmentObject private var settings: AppSettings
    let amount: Double
    let done: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(spacing: 1) {
                if done {
                    Image(systemName: "checkmark")
                        .font(.system(size: 9, weight: .bold))
                        .transition(.scale.combined(with: .opacity))
                }
                Text(fmt(amount, currency: settings.currency))
                    .font(.system(size: 15, weight: .semibold, design: .rounded))
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
            }
            .foregroundColor(done ? .onAccent : .textC)
            .frame(maxWidth: .infinity)
            .frame(height: 54)
            .background(done ? Color.accentC : Color.surface2)
            .clipShape(Capsule())
        }
        .buttonStyle(.plain)
        .accessibilityLabel("\(fmt(amount, currency: settings.currency)), \(done ? "marcada" : "sin marcar")")
    }
}

// MARK: - Hojas

struct NewGoalSheet: View {
    @EnvironmentObject private var store: Store
    @EnvironmentObject private var settings: AppSettings
    @Environment(\.dismiss) private var dismiss
    @State private var name = ""
    @State private var targetText = ""
    @State private var style: TableStyle = .sequential
    @State private var count = 24
    @State private var hasDeadline = false
    @State private var deadline = Calendar.current.date(byAdding: .month, value: 3, to: Date()) ?? Date()
    @State private var iconName = "target"
    @State private var themeName = GoalTheme.sage.rawValue
    @State private var motivation = ""
    @State private var category: GoalCategory = .other
    private let counts = [16, 24, 36, 52, 100]

    var body: some View {
        NavigationStack {
            Form {
                Section("Nombre de la meta") { TextField("Ej. Para mi moto", text: $name) }
                Section("Categoría") {
                    CategoryPicker(selection: $category)
                        .listRowInsets(EdgeInsets(top: 10, leading: 12, bottom: 10, trailing: 12))
                }
                Section("Monto objetivo (\(settings.currency.currencyCode))") { TextField("1500", text: $targetText).keyboardType(.decimalPad) }
                Section("Estilo de tabla") {
                    Picker("Estilo", selection: $style) {
                        ForEach(TableStyle.allCases, id: \.self) { style in Text(style.rawValue).tag(style) }
                    }
                    .pickerStyle(.segmented)
                }
                if style == .pattern {
                    Section("Cantidad de casillas") {
                        Picker("Casillas", selection: $count) {
                            ForEach(counts, id: \.self) { count in Text("\(count)").tag(count) }
                        }
                        .pickerStyle(.segmented)
                    }
                }
                Section("Plan de ahorro") {
                    Toggle("Definir fecha límite", isOn: $hasDeadline)
                        .tint(GoalTheme(themeName: themeName).tint)
                    if hasDeadline {
                        DatePicker(
                            "Fecha límite",
                            selection: $deadline,
                            in: Date()...,
                            displayedComponents: .date
                        )
                    }
                    Text(hasDeadline
                         ? "Te mostraremos el ritmo semanal necesario para llegar a tiempo."
                         : "Puedes agregar una fecha límite más tarde desde la meta.")
                        .font(.caption)
                        .foregroundColor(.mutedC)
                }
                Section("Personaliza tu meta") {
                    GoalThemePicker(themeName: $themeName)
                        .padding(.vertical, 4)
                    GoalIconPicker(iconName: $iconName)
                        .padding(.vertical, 4)
                }
                Section("¿Para qué ahorras?") {
                    TextField("Ej. Mi moto, mi viaje o tranquilidad", text: $motivation, axis: .vertical)
                        .lineLimit(2...3)
                    Text("Esta nota aparecerá en la portada de la meta.")
                        .font(.caption)
                        .foregroundColor(.mutedC)
                }
                Text(style == .sequential ? "Una casilla por cada dólar, del 1 hasta completar tu meta." : "Montos variados repartidos en las casillas elegidas.")
                    .font(.caption).foregroundColor(.mutedC)
            }
            .navigationTitle("Nueva meta")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Crear tabla") {
                        guard let target = Double(targetText), target > 0 else { return }
                        store.addGoal(
                            name: name,
                            target: target,
                            style: style,
                            count: count,
                            deadline: hasDeadline ? deadline : nil,
                            iconName: iconName,
                            themeName: themeName,
                            motivation: motivation,
                            category: category
                        )
                        dismiss()
                    }
                }
            }
        }
    }
}

struct DepositSheet: View {
    @EnvironmentObject private var store: Store
    @EnvironmentObject private var settings: AppSettings
    @Environment(\.dismiss) private var dismiss
    let goal: Goal
    @State private var amountText = ""
    @State private var note = ""
    @State private var date = Date()

    var body: some View {
        NavigationStack {
            Form {
                Section("Monto (\(settings.currency.currencyCode))") { TextField("20", text: $amountText).keyboardType(.decimalPad) }
                Section("Nota (opcional)") { TextField("Ej. Ahorro de la semana", text: $note) }
                Section("Fecha") {
                    DatePicker("Registrar el", selection: $date, displayedComponents: [.date, .hourAndMinute])
                }
                Text("Este monto se suma directo a tu progreso, sin necesidad de marcar una casilla.")
                    .font(.caption).foregroundColor(.mutedC)
            }
            .navigationTitle("Registrar depósito")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Agregar") {
                        guard let amount = Double(amountText), amount > 0 else { return }
                        store.addManualDeposit(goal, amount: amount, note: note, date: date)
                        dismiss()
                    }
                }
            }
        }
    }
}

struct RenameSheet: View {
    @EnvironmentObject private var store: Store
    @Environment(\.dismiss) private var dismiss
    let goal: Goal
    @State private var name = ""

    var body: some View {
        NavigationStack {
            Form { Section("Nombre") { TextField("Nombre de la meta", text: $name) } }
                .navigationTitle("Editar meta")
                .onAppear { name = goal.name }
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { dismiss() } }
                    ToolbarItem(placement: .confirmationAction) {
                        Button("Guardar") { store.rename(goal, to: name); dismiss() }
                    }
                }
        }
    }
}
