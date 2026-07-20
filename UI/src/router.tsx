import { Navigate, Route, Routes } from "react-router-dom"
import { ApplicationLayout } from "@/components/layout/ApplicationLayout"
import { DashboardPage } from "@/pages/DashboardPage"
import { TranslationsPage } from "@/pages/TranslationsPage"
import { AiProvidersPage } from "@/pages/AiProvidersPage"
import { AppearanceSettingsPage } from "@/pages/AppearanceSettingsPage"

export function AppRoutes() {
  return (
    <Routes>
      <Route element={<ApplicationLayout />}>
        <Route path="/" element={<Navigate to="/dashboard" replace />} />
        <Route path="/dashboard" element={<DashboardPage />} />
        <Route path="/translations" element={<TranslationsPage />} />
        <Route path="/ai-providers" element={<AiProvidersPage />} />
        <Route path="/settings/appearance" element={<AppearanceSettingsPage />} />
        <Route path="*" element={<Navigate to="/dashboard" replace />} />
      </Route>
    </Routes>
  )
}
