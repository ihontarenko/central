import { Bot, Languages, type LucideIcon } from "lucide-react"

export interface NavigationItem {
  title: string
  translationKey: string
  path: string
  icon: LucideIcon
  isBuilt: boolean
  description: string
}

export interface NavigationGroup {
  title: string
  translationKey: string
  items: NavigationItem[]
}

// Starts with exactly one tenant — translations, moved out of Moneta/BE (see PLAN.md's "What this
// is"). Grows one item at a time as future shared concerns (file storage, email, notifications)
// actually land here; don't pre-build placeholder entries for those ahead of time.
export const navigationGroups: NavigationGroup[] = [
  {
    title: "Platform",
    translationKey: "nav.group.platform",
    items: [
      {
        title: "Translations",
        translationKey: "nav.translations",
        path: "/translations",
        icon: Languages,
        isBuilt: true,
        description: "",
      },
      {
        title: "AI Providers",
        translationKey: "nav.aiProviders",
        path: "/ai-providers",
        icon: Bot,
        isBuilt: true,
        description: "",
      },
    ],
  },
]

export const allNavigationItems = navigationGroups.flatMap((group) => group.items)
