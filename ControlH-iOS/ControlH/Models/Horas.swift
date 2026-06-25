import Foundation

// PC session record — hora_apagado == nil means PC is still ON
struct Horas: Codable, Identifiable {
    let id: Int
    let user: String
    let hora_encendido: Date?
    let hora_apagado: Date?
    let minutosInactivo: Int?
    let listaApps: String?

    var isOn: Bool { hora_apagado == nil }

    // Duration in seconds; uses current time as end if the PC is still on
    var durationSeconds: TimeInterval {
        guard let start = hora_encendido else { return 0 }
        let end = hora_apagado ?? Date()
        return max(0, end.timeIntervalSince(start))
    }

    var durationFormatted: String {
        let s = Int(durationSeconds)
        let hh = s / 3600
        let mm = (s % 3600) / 60
        let ss = s % 60
        return String(format: "%02d:%02d:%02d", hh, mm, ss)
    }
}
