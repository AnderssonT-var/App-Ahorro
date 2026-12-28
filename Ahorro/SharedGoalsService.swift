//
//  SharedGoalsService.swift
//  Ahorro
//
//  Metas compartidas en iPhone, con el MISMO proyecto de Firebase y las
//  mismas reglas que Ahorro para Android, así una familia puede ahorrar
//  junta desde iPhone y Android.
//
//  Se habla con Firebase por su API REST (Auth anónima + Firestore), sin SDK:
//  la configuración vive en `Firebase.plist`, que solo está en la Mac de
//  Andersson y nunca se sube a GitHub. Sin ese archivo la función se oculta.
//

import Combine
import Foundation
import SwiftUI

// MARK: - Modelo

struct SharedMember: Identifiable, Equatable {
    let uid: String
    let name: String
    let isModerator: Bool
    var id: String { uid }
}

struct SharedContribution: Identifiable, Equatable {
    let id: String
    let uid: String
    let name: String
    let amountCents: Int64
    let note: String?
    let at: Date
}

struct SharedMemberTotal: Identifiable {
    let uid: String
    let name: String
    let isModerator: Bool
    let totalCents: Int64
    let contributions: [SharedContribution]
    let stillMember: Bool
    var id: String { uid }
}

struct SharedGoal: Identifiable, Equatable {
    let id: String
    var name: String
    var theme: String
    var icon: String
    var targetCents: Int64
    var currency: String
    var code: String
    var moderatorUid: String
    var memberUids: [String]
    var members: [SharedMember]
    /// Más recientes primero.
    var contributions: [SharedContribution]

    var savedCents: Int64 { contributions.reduce(0) { $0 + $1.amountCents } }
    var remainingCents: Int64 { max(0, targetCents - savedCents) }
    var progress: Double { targetCents > 0 ? min(1, Double(savedCents) / Double(targetCents)) : 0 }
    var saved: Double { Double(savedCents) / 100 }
    var target: Double { Double(targetCents) / 100 }
    var remaining: Double { Double(remainingCents) / 100 }

    func isModerator(_ uid: String?) -> Bool { uid != nil && uid == moderatorUid }

    /// Totales por participante, de mayor a menor aporte (incluye a quien ya salió).
    func totalsByMember() -> [SharedMemberTotal] {
        let byUid = Dictionary(grouping: contributions, by: \.uid)
        let memberIDs = Set(members.map(\.uid))
        let current = members.map { member in
            SharedMemberTotal(uid: member.uid, name: member.name, isModerator: member.isModerator,
                              totalCents: byUid[member.uid, default: []].reduce(0) { $0 + $1.amountCents },
                              contributions: byUid[member.uid, default: []], stillMember: true)
        }
        let former = byUid.filter { !memberIDs.contains($0.key) }.map { uid, list in
            SharedMemberTotal(uid: uid, name: list.first?.name ?? "", isModerator: false,
                              totalCents: list.reduce(0) { $0 + $1.amountCents }, contributions: list, stillMember: false)
        }
        return (current + former).sorted {
            if $0.totalCents != $1.totalCents { return $0.totalCents > $1.totalCents }
            if $0.isModerator != $1.isModerator { return $0.isModerator }
            return $0.name.lowercased() < $1.name.lowercased()
        }
    }
}

enum InviteCode {
    static let length = 6
    private static let alphabet = Array("23456789ABCDEFGHJKMNPQRSTUVWXYZ")

    static func generate() -> String { String((0..<length).map { _ in alphabet.randomElement()! }) }

    /// "k7q 29p", "K7Q-29P" → "K7Q29P"; nil si no es válido.
    static func normalize(_ input: String) -> String? {
        let clean = input.uppercased().filter { $0.isLetter || $0.isNumber }
        guard clean.count == length, clean.allSatisfy({ alphabet.contains($0) }) else { return nil }
        return clean
    }

    static func pretty(_ code: String) -> String {
        code.count == length ? "\(code.prefix(3))-\(code.suffix(3))" : code
    }
}

/// Íconos compartidos: Android guarda nombres de Material, iPhone usa SF Symbols.
enum SharedIcon {
    static let pairs: [(material: String, symbol: String)] = [
        ("savings", "banknote.fill"), ("target", "target"), ("flag", "flag.fill"),
        ("directions_car", "car.fill"), ("flight", "airplane"), ("home", "house.fill"),
        ("two_wheeler", "bicycle"), ("school", "graduationcap.fill"), ("medical_services", "cross.case.fill"),
        ("redeem", "gift.fill"), ("favorite", "heart.fill"), ("work", "briefcase.fill"),
        ("auto_awesome", "sparkles"), ("beach_access", "beach.umbrella.fill"), ("smartphone", "iphone"),
        ("pets", "pawprint.fill"), ("eco", "leaf.fill"), ("water", "drop.fill"), ("sunny", "sun.max.fill"),
    ]

    static func symbol(for material: String) -> String {
        pairs.first { $0.material == material }?.symbol ?? "banknote.fill"
    }

    static func material(for symbol: String) -> String {
        pairs.first { $0.symbol == symbol }?.material ?? "savings"
    }
}

enum SharedError: LocalizedError {
    case unavailable, offline, denied, notFound, invalidCode, unknown(String)

    var errorDescription: String? {
        switch self {
        case .unavailable: "Las metas compartidas no están disponibles en esta versión."
        case .offline: "Sin conexión. Inténtalo cuando tengas internet."
        case .denied: "No tienes permiso para hacer eso en esta meta."
        case .notFound: "No encontramos una meta con ese código."
        case .invalidCode: "El código tiene 6 letras y números, por ejemplo K7Q-29P."
        case .unknown(let detail): "Algo salió mal. \(detail)"
        }
    }
}

// MARK: - Cliente REST de Firebase

nonisolated private struct FirebaseConfig: Sendable {
    let projectID: String
    let apiKey: String

    static func load() -> FirebaseConfig? {
        guard let url = Bundle.main.url(forResource: "Firebase", withExtension: "plist"),
              let data = try? Data(contentsOf: url),
              let plist = try? PropertyListSerialization.propertyList(from: data, format: nil) as? [String: Any],
              let project = plist["PROJECT_ID"] as? String, !project.isEmpty,
              let key = plist["API_KEY"] as? String, !key.isEmpty
        else { return nil }
        return FirebaseConfig(projectID: project, apiKey: key)
    }
}

/// Valores de Firestore (formato REST).
nonisolated private enum FV {
    static func string(_ s: String) -> [String: Any] { ["stringValue": s] }
    static func int(_ i: Int64) -> [String: Any] { ["integerValue": String(i)] }
    static func strings(_ list: [String]) -> [String: Any] { ["arrayValue": ["values": list.map(string)]] }
    static let null: [String: Any] = ["nullValue": NSNull()]

    static func readString(_ fields: [String: Any], _ key: String) -> String {
        (fields[key] as? [String: Any])?["stringValue"] as? String ?? ""
    }

    static func readOptionalString(_ fields: [String: Any], _ key: String) -> String? {
        (fields[key] as? [String: Any])?["stringValue"] as? String
    }

    static func readInt(_ fields: [String: Any], _ key: String) -> Int64 {
        guard let value = fields[key] as? [String: Any] else { return 0 }
        if let text = value["integerValue"] as? String { return Int64(text) ?? 0 }
        if let number = value["doubleValue"] as? Double { return Int64(number) }
        return 0
    }

    static func readStrings(_ fields: [String: Any], _ key: String) -> [String] {
        let values = ((fields[key] as? [String: Any])?["arrayValue"] as? [String: Any])?["values"] as? [[String: Any]] ?? []
        return values.compactMap { $0["stringValue"] as? String }
    }

    static func readDate(_ fields: [String: Any], _ key: String) -> Date {
        guard let text = (fields[key] as? [String: Any])?["timestampValue"] as? String else { return Date() }
        let formatter = ISO8601DateFormatter()
        formatter.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
        if let date = formatter.date(from: text) { return date }
        formatter.formatOptions = [.withInternetDateTime]
        return formatter.date(from: text) ?? Date()
    }
}

private actor FirebaseClient {
    private let config: FirebaseConfig
    private let defaults = UserDefaults.standard
    private var idToken: String?
    private var tokenExpiry = Date.distantPast

    init(config: FirebaseConfig) { self.config = config }

    var root: String { "projects/\(config.projectID)/databases/(default)/documents" }
    private var base: String { "https://firestore.googleapis.com/v1/\(root)" }

    var storedUID: String? { defaults.string(forKey: "shared.uid") }

    // Auth anónima: una identidad por teléfono, sin correo ni contraseña.
    func uid() async throws -> String {
        _ = try await token()
        guard let uid = storedUID else { throw SharedError.unknown("Sin identidad") }
        return uid
    }

    private func token() async throws -> String {
        if let idToken, Date() < tokenExpiry { return idToken }
        if let refresh = defaults.string(forKey: "shared.refreshToken") {
            var request = URLRequest(url: URL(string: "https://securetoken.googleapis.com/v1/token?key=\(config.apiKey)")!)
            request.httpMethod = "POST"
            request.setValue("application/x-www-form-urlencoded", forHTTPHeaderField: "Content-Type")
            request.httpBody = "grant_type=refresh_token&refresh_token=\(refresh)".data(using: .utf8)
            if let json = try? await send(request, authorized: false),
               let token = json["id_token"] as? String {
                store(token: token, refresh: json["refresh_token"] as? String, uid: json["user_id"] as? String,
                      expires: json["expires_in"] as? String)
                return token
            }
        }
        var request = URLRequest(url: URL(string: "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=\(config.apiKey)")!)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        request.httpBody = try JSONSerialization.data(withJSONObject: ["returnSecureToken": true])
        let json = try await send(request, authorized: false)
        guard let token = json["idToken"] as? String else { throw SharedError.unknown("Sin sesión") }
        store(token: token, refresh: json["refreshToken"] as? String, uid: json["localId"] as? String,
              expires: json["expiresIn"] as? String)
        return token
    }

    private func store(token: String, refresh: String?, uid: String?, expires: String?) {
        idToken = token
        tokenExpiry = Date().addingTimeInterval((Double(expires ?? "3600") ?? 3600) - 120)
        if let refresh { defaults.set(refresh, forKey: "shared.refreshToken") }
        if let uid { defaults.set(uid, forKey: "shared.uid") }
    }

    @discardableResult
    private func send(_ request: URLRequest, authorized: Bool) async throws -> [String: Any] {
        var request = request
        request.timeoutInterval = 15
        if authorized {
            request.setValue("Bearer \(try await token())", forHTTPHeaderField: "Authorization")
        }
        let data: Data
        let response: URLResponse
        do {
            (data, response) = try await URLSession.shared.data(for: request)
        } catch {
            throw SharedError.offline
        }
        let status = (response as? HTTPURLResponse)?.statusCode ?? 0
        let object = try? JSONSerialization.jsonObject(with: data)
        if status == 403 { throw SharedError.denied }
        if status == 404 { throw SharedError.notFound }
        guard (200..<300).contains(status) else {
            let message = ((object as? [String: Any])?["error"] as? [String: Any])?["message"] as? String
            throw SharedError.unknown(message ?? "Código \(status)")
        }
        if let dict = object as? [String: Any] { return dict }
        if let list = object as? [Any] { return ["list": list] }
        return [:]
    }

    private func request(_ method: String, _ path: String, body: [String: Any]? = nil) async throws -> [String: Any] {
        var request = URLRequest(url: URL(string: "\(base)\(path)")!)
        request.httpMethod = method
        if let body {
            request.setValue("application/json", forHTTPHeaderField: "Content-Type")
            request.httpBody = try JSONSerialization.data(withJSONObject: body)
        }
        return try await send(request, authorized: true)
    }

    // MARK: Lecturas

    func get(_ path: String) async throws -> [String: Any] {
        try await request("GET", "/\(path)")
    }

    func runQuery(parent: String = "", _ query: [String: Any]) async throws -> [[String: Any]] {
        let path = parent.isEmpty ? ":runQuery" : "/\(parent):runQuery"
        let json = try await request("POST", path, body: ["structuredQuery": query])
        let rows = json["list"] as? [[String: Any]] ?? []
        return rows.compactMap { $0["document"] as? [String: Any] }
    }

    func list(_ path: String) async throws -> [[String: Any]] {
        let json = try await request("GET", "/\(path)?pageSize=300")
        return json["documents"] as? [[String: Any]] ?? []
    }

    // MARK: Escritura en lote (todo o nada)

    func commit(_ writes: [[String: Any]]) async throws {
        _ = try await request("POST", ":commit", body: ["writes": writes])
    }

    func name(_ path: String) -> String { "\(root)/\(path)" }

    static func newID() -> String {
        let chars = Array("ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789")
        return String((0..<20).map { _ in chars.randomElement()! })
    }
}

// MARK: - Estado para la interfaz

@MainActor
final class SharedGoalsStore: ObservableObject {
    @Published private(set) var goals: [SharedGoal] = []
    @Published private(set) var isLoading = false
    @Published private(set) var myUID: String?
    @Published var errorMessage: String?

    private let client: FirebaseClient?
    private var polling: Task<Void, Never>?

    var isAvailable: Bool { client != nil }

    init() {
        if let config = FirebaseConfig.load() {
            client = FirebaseClient(config: config)
            myUID = UserDefaults.standard.string(forKey: "shared.uid")
        } else {
            client = nil
        }
    }

    func goal(_ id: String) -> SharedGoal? { goals.first { $0.id == id } }

    /// Solo se conecta si este teléfono ya tiene metas compartidas.
    var hasIdentity: Bool { UserDefaults.standard.string(forKey: "shared.uid") != nil }

    func startPolling() {
        guard isAvailable, hasIdentity, polling == nil else { return }
        polling = Task { [weak self] in
            while !Task.isCancelled {
                await self?.refresh()
                try? await Task.sleep(for: .seconds(15))
            }
        }
    }

    func stopPolling() {
        polling?.cancel()
        polling = nil
    }

    func refresh() async {
        guard let client, hasIdentity else { return }
        isLoading = true
        defer { isLoading = false }
        do {
            let uid = try await client.uid()
            myUID = uid
            let docs = try await client.runQuery([
                "from": [["collectionId": "goals"]],
                "where": ["fieldFilter": [
                    "field": ["fieldPath": "memberUids"], "op": "ARRAY_CONTAINS", "value": FV.string(uid),
                ]],
            ])
            var loaded: [SharedGoal] = []
            for doc in docs {
                guard let name = doc["name"] as? String, let fields = doc["fields"] as? [String: Any] else { continue }
                let id = String(name.split(separator: "/").last ?? "")
                let members = try await client.list("goals/\(id)/members").compactMap { member -> SharedMember? in
                    guard let path = member["name"] as? String, let f = member["fields"] as? [String: Any] else { return nil }
                    return SharedMember(uid: String(path.split(separator: "/").last ?? ""),
                                        name: FV.readString(f, "name"),
                                        isModerator: FV.readString(f, "role") == "moderator")
                }
                let contributions = try await client.runQuery(parent: "goals/\(id)", [
                    "from": [["collectionId": "contributions"]],
                    "orderBy": [["field": ["fieldPath": "at"], "direction": "DESCENDING"]],
                    "limit": 500,
                ]).compactMap { c -> SharedContribution? in
                    guard let path = c["name"] as? String, let f = c["fields"] as? [String: Any] else { return nil }
                    return SharedContribution(id: String(path.split(separator: "/").last ?? ""),
                                              uid: FV.readString(f, "uid"), name: FV.readString(f, "name"),
                                              amountCents: FV.readInt(f, "amountCents"),
                                              note: FV.readOptionalString(f, "note"), at: FV.readDate(f, "at"))
                }
                loaded.append(SharedGoal(
                    id: id, name: FV.readString(fields, "name"), theme: FV.readString(fields, "theme"),
                    icon: FV.readString(fields, "icon"), targetCents: FV.readInt(fields, "targetCents"),
                    currency: FV.readString(fields, "currency"), code: FV.readString(fields, "code"),
                    moderatorUid: FV.readString(fields, "moderatorUid"),
                    memberUids: FV.readStrings(fields, "memberUids"), members: members, contributions: contributions
                ))
            }
            goals = loaded.sorted { $0.name.lowercased() < $1.name.lowercased() }
        } catch {
            // En segundo plano no se molesta con errores de red.
        }
    }

    private func requireClient() throws -> FirebaseClient {
        guard let client else { throw SharedError.unavailable }
        return client
    }

    // MARK: Acciones

    func create(name: String, targetCents: Int64, theme: String, iconSymbol: String,
                currency: String, myName: String) async throws -> String {
        let client = try requireClient()
        let uid = try await client.uid()
        var code = InviteCode.generate()
        for _ in 0..<5 {
            if (try? await client.get("invites/\(code)")) == nil { break }
            code = InviteCode.generate()
        }
        let id = FirebaseClient.newID()
        let goalName = await client.name("goals/\(id)")
        let memberName = await client.name("goals/\(id)/members/\(uid)")
        let inviteName = await client.name("invites/\(code)")
        try await client.commit([
            [
                "update": ["name": goalName, "fields": [
                    "name": FV.string(name), "theme": FV.string(theme),
                    "icon": FV.string(SharedIcon.material(for: iconSymbol)), "targetCents": FV.int(targetCents),
                    "currency": FV.string(currency), "code": FV.string(code), "moderatorUid": FV.string(uid),
                    "memberUids": FV.strings([uid]),
                ]],
                "updateTransforms": [["fieldPath": "createdAt", "setToServerValue": "REQUEST_TIME"]],
                "currentDocument": ["exists": false],
            ],
            [
                "update": ["name": memberName, "fields": [
                    "name": FV.string(myName), "role": FV.string("moderator"), "code": FV.string(code),
                ]],
                "updateTransforms": [["fieldPath": "joinedAt", "setToServerValue": "REQUEST_TIME"]],
            ],
            ["update": ["name": inviteName, "fields": ["goalId": FV.string(id)]]],
        ])
        myUID = uid
        await refresh()
        startPolling()
        return id
    }

    func join(code input: String, myName: String) async throws -> String {
        guard let code = InviteCode.normalize(input) else { throw SharedError.invalidCode }
        let client = try requireClient()
        let uid = try await client.uid()
        let invite: [String: Any]
        do {
            invite = try await client.get("invites/\(code)")
        } catch SharedError.notFound {
            throw SharedError.notFound
        }
        let goalID = FV.readString(invite["fields"] as? [String: Any] ?? [:], "goalId")
        guard !goalID.isEmpty else { throw SharedError.notFound }
        myUID = uid
        await refresh()
        if goals.contains(where: { $0.id == goalID }) { return goalID }
        let goalName = await client.name("goals/\(goalID)")
        let memberName = await client.name("goals/\(goalID)/members/\(uid)")
        try await client.commit([
            [
                "update": ["name": memberName, "fields": [
                    "name": FV.string(myName), "role": FV.string("member"), "code": FV.string(code),
                ]],
                "updateTransforms": [["fieldPath": "joinedAt", "setToServerValue": "REQUEST_TIME"]],
            ],
            ["transform": ["document": goalName, "fieldTransforms": [
                ["fieldPath": "memberUids", "appendMissingElements": ["values": [FV.string(uid)]]],
            ]]],
        ])
        await refresh()
        startPolling()
        return goalID
    }

    func contribute(_ goal: SharedGoal, amountCents: Int64, note: String?, myName: String) async throws {
        let client = try requireClient()
        let uid = try await client.uid()
        let path = await client.name("goals/\(goal.id)/contributions/\(FirebaseClient.newID())")
        let cleanNote = note?.trimmingCharacters(in: .whitespacesAndNewlines)
        try await client.commit([[
            "update": ["name": path, "fields": [
                "uid": FV.string(uid), "name": FV.string(myName), "amountCents": FV.int(amountCents),
                "note": (cleanNote?.isEmpty ?? true) ? FV.null : FV.string(String(cleanNote!.prefix(80))),
            ]],
            "updateTransforms": [["fieldPath": "at", "setToServerValue": "REQUEST_TIME"]],
            "currentDocument": ["exists": false],
        ]])
        await refresh()
    }

    func deleteContribution(_ goal: SharedGoal, _ contribution: SharedContribution) async throws {
        let client = try requireClient()
        try await client.commit([["delete": await client.name("goals/\(goal.id)/contributions/\(contribution.id)")]])
        await refresh()
    }

    func update(_ goal: SharedGoal, name: String, targetCents: Int64) async throws {
        let client = try requireClient()
        let path = await client.name("goals/\(goal.id)")
        try await client.commit([[
            "update": ["name": path, "fields": ["name": FV.string(name), "targetCents": FV.int(targetCents)]],
            "updateMask": ["fieldPaths": ["name", "targetCents"]],
            "currentDocument": ["exists": true],
        ]])
        await refresh()
    }

    func removeMember(_ goal: SharedGoal, uid: String) async throws {
        let client = try requireClient()
        try await client.commit([
            ["delete": await client.name("goals/\(goal.id)/members/\(uid)")],
            ["transform": ["document": await client.name("goals/\(goal.id)"), "fieldTransforms": [
                ["fieldPath": "memberUids", "removeAllFromArray": ["values": [FV.string(uid)]]],
            ]]],
        ])
        await refresh()
    }

    func leave(_ goal: SharedGoal) async throws {
        let client = try requireClient()
        let uid = try await client.uid()
        try await removeMember(goal, uid: uid)
        goals.removeAll { $0.id == goal.id }
    }

    func delete(_ goal: SharedGoal) async throws {
        let client = try requireClient()
        var writes: [[String: Any]] = []
        for contribution in goal.contributions {
            writes.append(["delete": await client.name("goals/\(goal.id)/contributions/\(contribution.id)")])
        }
        for member in goal.members {
            writes.append(["delete": await client.name("goals/\(goal.id)/members/\(member.uid)")])
        }
        if !goal.code.isEmpty { writes.append(["delete": await client.name("invites/\(goal.code)")]) }
        writes.append(["delete": await client.name("goals/\(goal.id)")])
        try await client.commit(writes)
        goals.removeAll { $0.id == goal.id }
    }

    /// Cambia el nombre con el que este teléfono aparece en todas sus metas.
    func rename(to myName: String) async throws {
        let client = try requireClient()
        guard let uid = myUID else { return }
        var writes: [[String: Any]] = []
        for goal in goals {
            writes.append([
                "update": ["name": await client.name("goals/\(goal.id)/members/\(uid)"),
                           "fields": ["name": FV.string(myName)]],
                "updateMask": ["fieldPaths": ["name"]],
            ])
        }
        if !writes.isEmpty { try await client.commit(writes) }
        await refresh()
    }

    /// Borra mis aportes, sale de las metas ajenas y elimina las propias.
    func deleteMyData() async throws {
        guard let uid = myUID else { return }
        for goal in goals {
            if goal.isModerator(uid) {
                try await delete(goal)
            } else {
                let client = try requireClient()
                var writes: [[String: Any]] = []
                for contribution in goal.contributions where contribution.uid == uid {
                    writes.append(["delete": await client.name("goals/\(goal.id)/contributions/\(contribution.id)")])
                }
                if !writes.isEmpty { try await client.commit(writes) }
                try await leave(goal)
            }
        }
        goals = []
    }
}
