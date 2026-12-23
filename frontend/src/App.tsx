import { Link, Navigate, NavLink, Route, Routes } from 'react-router';
import { AuthPage } from './pages/AuthPage';
import { CreateMatchPage } from './pages/CreateMatchPage';
import { MatchesPage } from './pages/MatchesPage';
import { MatchPage } from './pages/MatchPage';
import { ProfilePage } from './pages/ProfilePage';
import { RankingPage } from './pages/RankingPage';
import { useSession } from './session';

export function App() {
  const { session, signOut } = useSession();

  if (!session) {
    return (
      <Routes>
        <Route path="/register" element={<AuthPage key="register" mode="register" />} />
        <Route path="*" element={<AuthPage key="login" mode="login" />} />
      </Routes>
    );
  }

  return (
    <>
      <header className="topbar">
        <Link to="/" className="brand">CourtConnect</Link>
        <nav aria-label="Main">
          <NavLink to="/" end>Matches</NavLink>
          <NavLink to="/ranking">Ranking</NavLink>
          <NavLink to={`/players/${session.username}`}>Profile</NavLink>
        </nav>
        <button type="button" className="link" onClick={signOut}>Sign out</button>
      </header>
      <main>
        <Routes>
          <Route path="/" element={<MatchesPage />} />
          <Route path="/matches/new" element={<CreateMatchPage />} />
          <Route path="/matches/:id" element={<MatchPage />} />
          <Route path="/ranking" element={<RankingPage />} />
          <Route path="/players/:username" element={<ProfilePage />} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </main>
    </>
  );
}
