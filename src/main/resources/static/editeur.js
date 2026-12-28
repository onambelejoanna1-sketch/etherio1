// Éditeur de devis / facture. Aucun montant n'est calculé ici : le serveur les lit dans les vues SQL.
const form = document.getElementById('editeur');
const sections = document.getElementById('sections');
const modele = document.getElementById('modeleArticles');
const $ = id => document.getElementById(id);
let minuteur, version = 0;

function champ(classe, type, texte, valeur) {
  const i = document.createElement('input');
  i.className = classe; i.type = type; i.placeholder = texte; i.title = texte; i.value = valeur ?? '';
  if (type === 'number') { i.min = '0.01'; i.step = '0.01'; }
  return i;
}
function bouton(texte, action) {
  const b = document.createElement('button');
  b.type = 'button'; b.textContent = texte; b.onclick = action;
  return b;
}
function ajouterLigne(corps, l = {}) {
  const div = document.createElement('div');
  div.className = 'ligne';
  const article = modele.cloneNode(true);
  article.removeAttribute('id'); article.hidden = false; article.className = 'article'; article.value = l.refArticle ?? '';
  const libelle = champ('libelle', 'text', 'Libellé', l.libelle);
  const qte = champ('quantite', 'number', 'Quantité', l.quantite ?? 1);
  const jours = champ('jours', 'number', 'Jours', l.nbJours ?? 1);
  const pers = champ('personnes', 'number', 'Personnes', l.nbPersonnes ?? 1);
  pers.step = pers.min = '1';
  const pu = champ('pu', 'number', 'PU HT', l.pu);
  const montant = document.createElement('output');
  const adapter = () => {
    const mo = article.selectedOptions[0]?.dataset.nature === 'MAIN_OEUVRE';
    qte.hidden = mo; jours.hidden = pers.hidden = !mo;
  };
  article.onchange = () => {
    const o = article.selectedOptions[0];
    pu.value = o.dataset.prix ?? ''; libelle.value = o.value ? o.textContent : '';
    adapter();
  };
  div.append(article, libelle, qte, jours, pers, pu, montant, bouton('×', () => { div.remove(); planifier(); }));
  corps.append(div);
  adapter();
}
function ajouterSection(s = { titre: '', lignes: [{}] }) {
  const bloc = document.createElement('fieldset');
  const titre = champ('titre', 'text', 'Titre de la section', s.titre);
  const corps = document.createElement('div');
  const sous = document.createElement('p');
  sous.className = 'sous-total';
  bloc.append(titre, corps,
    bouton('+ Ligne', () => ajouterLigne(corps)),
    bouton('Retirer la section', () => { bloc.remove(); planifier(); }), sous);
  sections.append(bloc);
  s.lignes.forEach(l => ajouterLigne(corps, l));
}

const nombre = v => v === '' || v == null ? null : Number(v);
function lire() {
  return {
    id: nombre(form.dataset.id), type: form.dataset.type,
    codeClient: $('codeClient').value, codeTaux: $('codeTaux').value,
    tauxRemise: nombre($('tauxRemise').value), montantRemise: nombre($('montantRemise').value),
    exonere: $('exonere').checked, motifExoneration: $('motifExoneration').value,
    dureeValidite: nombre($('dureeValidite')?.value), echeance: $('echeance')?.value || null,
    sections: [...sections.children].map(s => ({
      titre: s.querySelector('.titre').value,
      lignes: [...s.querySelectorAll('.ligne')].filter(l => l.querySelector('.article').value).map(l => ({
        refArticle: l.querySelector('.article').value, libelle: l.querySelector('.libelle').value,
        quantite: nombre(l.querySelector('.quantite').value), nbJours: nombre(l.querySelector('.jours').value),
        nbPersonnes: nombre(l.querySelector('.personnes').value), pu: nombre(l.querySelector('.pu').value)
      }))
    }))
  };
}
async function envoyer(url, corps) {
  const r = await fetch(url, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(corps) });
  if (!r.ok) {
    let message = await r.text();
    try { message = JSON.parse(message).message; } catch (e) { /* texte simple */ }
    throw new Error((message || 'Saisie invalide.').slice(0, 200));
  }
  return r.json();
}
async function apercu() {
  const v = ++version;
  try {
    const a = await envoyer('/editeur/apercu', lire());
    if (v !== version) return; // une saisie plus récente est en cours
    $('erreur').textContent = '';
    for (const k of ['total_ht_brut', 'remise', 'net_ht', 'montant_tva', 'total_ttc'])
      $(k).textContent = Number(a.totaux[k]).toLocaleString('fr-FR');
    [...sections.children].forEach((s, i) => {
      s.querySelector('.sous-total').textContent = 'Sous-total : ' + Number(a.sousTotaux[i] ?? 0).toLocaleString('fr-FR');
      let j = 0;
      s.querySelectorAll('.ligne').forEach(l => {
        l.querySelector('output').textContent = l.querySelector('.article').value
          ? Number(a.montants[i][j++]).toLocaleString('fr-FR') : '';
      });
    });
  } catch (e) {
    if (v === version) $('erreur').textContent = e.message;
  }
}
function planifier() { clearTimeout(minuteur); minuteur = setTimeout(apercu, 400); }

form.addEventListener('input', planifier);
form.addEventListener('change', planifier);
form.addEventListener('submit', async e => {
  e.preventDefault();
  try {
    const r = await envoyer('/editeur/enregistrer', lire());
    location.href = '/documents/' + r.id + '/totaux';
  } catch (err) { $('erreur').textContent = err.message; }
});
$('ajouterSection').onclick = () => ajouterSection();

(async () => {
  if (!form.dataset.id) { ajouterSection(); return; }
  const r = await fetch('/editeur/' + form.dataset.id + '/donnees');
  if (!r.ok) { $('erreur').textContent = 'Ce document ne peut pas être modifié.'; return; }
  const d = await r.json();
  for (const k of ['codeClient', 'codeTaux', 'tauxRemise', 'montantRemise', 'motifExoneration', 'dureeValidite', 'echeance'])
    if ($(k) && d[k] != null) $(k).value = d[k];
  $('exonere').checked = !!d.exonere;
  d.sections.forEach(s => ajouterSection(s));
  planifier();
})();
