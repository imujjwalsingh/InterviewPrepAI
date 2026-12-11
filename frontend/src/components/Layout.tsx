import { NavLink, Outlet } from "react-router";
import { useAuth } from "../auth/AuthContext";

export function Layout({ wide = false }: { wide?: boolean }) {
  const { user, logout } = useAuth();
  const links = [
    { to: "/", label: "Dashboard", end: true },
    ...(user?.role === "ADMIN" ? [{ to: "/admin", label: "Admin", end: false }] : []),
  ];
  return (
    <div className="flex min-h-screen flex-col">
      <header className="sticky top-0 z-40 border-b border-slate-200 bg-white/80 backdrop-blur dark:border-slate-800 dark:bg-slate-950/80">
        <div className={`mx-auto flex h-14 items-center gap-2 px-4 sm:gap-6 ${wide ? "max-w-none" : "max-w-7xl"}`}>
          <NavLink to="/" className="flex items-center gap-2 font-semibold">
            <img src="/favicon.svg" alt="" className="h-6 w-6" />
            <span className="hidden sm:inline">InterviewPrep AI</span>
          </NavLink>
          <nav className="flex gap-1">
            {links.map((link) => (
              <NavLink
                key={link.to}
                to={link.to}
                end={link.end}
                className={({ isActive }) =>
                  `rounded-md px-2 py-1.5 text-sm font-medium sm:px-3 ${
                    isActive
                      ? "bg-brand-50 text-brand-700 dark:bg-brand-600/20 dark:text-brand-100"
                      : "text-slate-600 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800"
                  }`
                }
              >
                {link.label}
              </NavLink>
            ))}
          </nav>
          <div className="ml-auto flex items-center gap-3 text-sm">
            <span className="hidden text-slate-500 sm:inline dark:text-slate-400">{user?.name}</span>
            <button
              onClick={logout}
              className="rounded-md px-2 py-1 whitespace-nowrap text-slate-600 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800"
            >
              Log out
            </button>
          </div>
        </div>
      </header>
      <main className={wide ? "flex min-h-0 flex-1 flex-col" : "mx-auto w-full max-w-7xl px-4 py-6"}>
        <Outlet />
      </main>
    </div>
  );
}
