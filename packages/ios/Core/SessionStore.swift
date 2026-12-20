//
//  SessionStore.swift
//  Screen And Steps
//
//  The sign-in token, in the Keychain the app shares with its extensions.
//

import Foundation
import Security

nonisolated enum SessionStore {
    private static let service = "dev.bene.screen-and-steps.session"
    private static let account = "token"

    static var token: String? {
        get { read(accessGroup: AppGroup.id) ?? read(accessGroup: nil) }
        set {
            delete(accessGroup: AppGroup.id)
            delete(accessGroup: nil)
            guard let newValue else { return }
            // The shared group lets the widgets and the monitor upload too. Should the group be
            // unavailable (an unsigned simulator build), the app alone still keeps the session.
            if !write(newValue, accessGroup: AppGroup.id) { _ = write(newValue, accessGroup: nil) }
        }
    }

    private static func query(accessGroup: String?) -> [String: Any] {
        var query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account,
        ]
        if let accessGroup { query[kSecAttrAccessGroup as String] = accessGroup }
        return query
    }

    private static func read(accessGroup: String?) -> String? {
        var query = query(accessGroup: accessGroup)
        query[kSecReturnData as String] = true
        query[kSecMatchLimit as String] = kSecMatchLimitOne
        var result: AnyObject?
        guard SecItemCopyMatching(query as CFDictionary, &result) == errSecSuccess,
              let data = result as? Data else { return nil }
        return String(data: data, encoding: .utf8)
    }

    private static func write(_ token: String, accessGroup: String?) -> Bool {
        var item = query(accessGroup: accessGroup)
        item[kSecValueData as String] = Data(token.utf8)
        // Readable in the background after the first unlock, so widgets and the monitor can upload.
        item[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        return SecItemAdd(item as CFDictionary, nil) == errSecSuccess
    }

    private static func delete(accessGroup: String?) {
        SecItemDelete(query(accessGroup: accessGroup) as CFDictionary)
    }
}
