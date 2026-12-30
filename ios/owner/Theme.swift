import SwiftUI
import UIKit

enum Theme {
    static let canvas = Color(uiColor: UIColor { trait in
        trait.userInterfaceStyle == .dark ? UIColor(red: 0.11, green: 0.10, blue: 0.09, alpha: 1) : UIColor(red: 0.96, green: 0.95, blue: 0.92, alpha: 1)
    })
    static let card = Color(uiColor: UIColor { trait in
        trait.userInterfaceStyle == .dark ? UIColor(red: 0.17, green: 0.16, blue: 0.15, alpha: 1) : .white
    })
    static let ink = Color(uiColor: UIColor { trait in
        trait.userInterfaceStyle == .dark ? UIColor(red: 0.96, green: 0.95, blue: 0.93, alpha: 1) : UIColor(red: 0.11, green: 0.10, blue: 0.09, alpha: 1)
    })
    static let muted = Color(uiColor: UIColor { trait in
        trait.userInterfaceStyle == .dark ? UIColor(red: 0.75, green: 0.72, blue: 0.68, alpha: 1) : UIColor(red: 0.34, green: 0.33, blue: 0.31, alpha: 1)
    })
    static let warning = Color(uiColor: UIColor { trait in
        trait.userInterfaceStyle == .dark ? UIColor(red: 0.98, green: 0.65, blue: 0.40, alpha: 1) : UIColor(red: 0.60, green: 0.20, blue: 0.07, alpha: 1)
    })
}
