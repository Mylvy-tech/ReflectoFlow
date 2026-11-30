import { useI18n } from 'vue-i18n'

type LocalizedText = {
  fr: string
  en: string
}

const l = (fr: string, en: string): LocalizedText => ({ fr, en })

export const site = {
  name: 'REFLECTO PRESTIGE',
  phone: '514-621-0031',
  phoneHref: 'tel:+15146210031',
  email: 'RS.partners@hotmail.com',
  emailHref: 'mailto:RS.partners@hotmail.com',
  instagram: '@reflectoprestige',
  instagramHref: 'https://www.instagram.com/reflectoprestige/',
  quotePath: '/quote-request',

  // Your teammate can set this to the real account route later.
  accountPath: null as string | null,

  // This notice is present in the Figma footer.
  showPrototypeNotice: true,
}

export const landing = {
  nav: {
    home: l('Accueil', 'Home'),
    services: l('Services', 'Services'),
    projects: l('Réalisations', 'Projects'),
    about: l('À propos', 'About'),
    faq: l('FAQ', 'FAQ'),
    contact: l('Contact', 'Contact'),
    account: l('Mon espace', 'My account'),
    quote: l('Soumission gratuite', 'Free quote'),
    request: l('Demander une soumission', 'Request a quote'),
    requestLong: l(
      'Demander une soumission gratuite',
      'Request a free quote',
    ),
    menu: l('Menu', 'Menu'),
    close: l('Fermer', 'Close'),
    navigation: l('Navigation principale', 'Main navigation'),
    language: l('Changer de langue', 'Change language'),
    skip: l('Aller au contenu', 'Skip to content'),
    subtitle: l('Pellicules pour vitres', 'Window films'),
    topbar: l(
      'Montréal et Rive-Sud · Service mobile à domicile · Soumission gratuite',
      'Montréal and South Shore · Mobile on-site service · Free quote',
    ),
  },

  hero: {
    badge: l(
      'Pellicules pour vitres · Montréal et Rive-Sud',
      'Window films · Montréal and South Shore',
    ),
    title: l(
      'Plus de confort.\nPlus d’intimité.\nMoins de chaleur.',
      'More comfort.\nMore privacy.\nLess heat.',
    ),
    description: l(
      'Reflecto Prestige installe des pellicules pour vitres chez vous : intimité, contrôle de la chaleur, protection UV, sécurité et décoration. Pour les maisons, les commerces, les bureaux et les condos.',
      'Reflecto Prestige installs window films at your home or business: privacy, heat control, UV protection, security and decoration. For houses, shops, offices and condos.',
    ),
    projects: l('Voir nos réalisations', 'See our projects'),
    imageAlt: l(
      'Façade d’une maison de ville avec pellicules pour vitres',
      'Townhouse façade with window films',
    ),
    assurances: [
      l('Soumission gratuite et personnalisée', 'Free, personalized quote'),
      l('Service mobile à domicile', 'Mobile on-site service'),
      l('Résidentiel et commercial', 'Residential and commercial'),
    ],
  },

  about: {
    eyebrow: l('QUI SOMMES-NOUS', 'ABOUT US'),
    title: l(
      'Des fenêtres plus confortables, sans les changer',
      'More comfortable windows, without replacing them',
    ),
    description: l(
      'Reflecto Prestige est une entreprise de Montréal spécialisée dans l’installation de pellicules pour vitres. Nos installateurs se déplacent chez vous, mesurent vos fenêtres, vous recommandent la pellicule adaptée à votre objectif, puis l’installent proprement.',
      'Reflecto Prestige is a Montréal company specializing in window film installation. Our installers come to you, measure your windows, recommend the right film for your goal, then install it cleanly.',
    ),
    imageAlt: l(
      'Fenêtre résidentielle donnant sur l’extérieur',
      'Residential window looking outside',
    ),
    items: [
      {
        title: l('Service mobile', 'Mobile service'),
        description: l(
          'Nous venons à vous, à Montréal et sur la Rive-Sud.',
          'We come to you, in Montréal and on the South Shore.',
        ),
      },
      {
        title: l('Tous types de projets', 'All types of projects'),
        description: l(
          'Résidentiel, commercial, bureau, condo et appartement.',
          'Residential, commercial, office, condo and apartment.',
        ),
      },
      {
        title: l('Soumission gratuite', 'Free quote'),
        description: l(
          'Une soumission personnalisée, préparée après l’évaluation sur place.',
          'A personalized quote, prepared after the on-site evaluation.',
        ),
      },
    ],
  },

  goals: {
    eyebrow: l('VOTRE OBJECTIF', 'YOUR GOAL'),
    title: l(
      'Que voulez-vous améliorer ?',
      'What do you want to improve?',
    ),
    description: l(
      'Dites-nous votre objectif : nous vous recommandons la bonne pellicule.',
      'Tell us your goal and we’ll recommend the right film.',
    ),
    items: [
      {
        title: l('Plus d’intimité', 'More privacy'),
        description: l(
          'Recommandé : Pellicule d’intimité ou miroir',
          'Recommended: Privacy or mirror film',
        ),
      },
      {
        title: l('Réduire la chaleur', 'Reduce heat'),
        description: l(
          'Recommandé : Pellicule solaire',
          'Recommended: Solar film',
        ),
      },
      {
        title: l('Bloquer les UV', 'Block UV rays'),
        description: l(
          'Recommandé : Pellicule anti-UV',
          'Recommended: Anti-UV film',
        ),
      },
      {
        title: l('Réduire l’éblouissement', 'Reduce glare'),
        description: l(
          'Recommandé : Pellicule solaire',
          'Recommended: Solar film',
        ),
      },
      {
        title: l('Améliorer l’apparence', 'Improve the look'),
        description: l(
          'Recommandé : Pellicule décorative',
          'Recommended: Decorative film',
        ),
      },
      {
        title: l('Sécurité', 'Security'),
        description: l(
          'Recommandé : Pellicule de sécurité',
          'Recommended: Security film',
        ),
      },
    ],
  },

  services: {
    eyebrow: l('NOS SERVICES', 'OUR SERVICES'),
    title: l('Six types de pellicules', 'Six types of film'),
    description: l(
      'Chaque pellicule répond à un besoin précis. Lors de l’évaluation, nous vous aidons à choisir.',
      'Each film meets a specific need. During the evaluation, we help you choose.',
    ),
    more: l('En savoir plus', 'Learn more'),
    items: [
      {
        id: 'mirror',
        image: '/images/mirror-film.png',
        title: l('Pellicule miroir', 'Mirror film'),
        description: l(
          'Effet miroir de jour : vous voyez dehors, mais on ne voit pas chez vous. Idéal pour vitrines et façades.',
          'Daytime mirror effect: you see out, but people can’t see in. Ideal for storefronts and façades.',
        ),
      },
      {
        id: 'solar',
        image: '/images/solar-film.png',
        title: l('Pellicule solaire', 'Solar film'),
        description: l(
          'Réduit la chaleur et l’éblouissement près des grandes fenêtres, pour plus de confort en été.',
          'Reduces heat and glare near large windows for more comfort in summer.',
        ),
      },
      {
        id: 'uv',
        image: '/images/uv-film.jpg',
        title: l('Pellicule anti-UV', 'Anti-UV film'),
        description: l(
          'Bloque une grande partie des rayons UV et aide à protéger planchers, meubles et décor de la décoloration.',
          'Blocks most UV rays and helps protect floors, furniture and decor from fading.',
        ),
      },
      {
        id: 'privacy',
        image: '/images/privacy-film.jpg',
        title: l('Pellicule d’intimité', 'Privacy film'),
        description: l(
          'Fini givré ou teinté pour salles de bain, bureaux et portes vitrées, sans perdre la lumière.',
          'Frosted or tinted finish for bathrooms, offices and glass doors, without losing light.',
        ),
      },
      {
        id: 'security',
        image: '/images/security-film.jpg',
        title: l('Pellicule de sécurité', 'Security film'),
        description: l(
          'Renforce la vitre et retient les éclats de verre en cas de bris.',
          'Strengthens the glass and holds shards together if it breaks.',
        ),
      },
      {
        id: 'decorative',
        image: '/images/decorative-film.jpg',
        title: l('Pellicule décorative', 'Decorative film'),
        description: l(
          'Motifs, bandes et finis givrés pour personnaliser vos vitres et vitrines.',
          'Patterns, bands and frosted finishes to personalize your windows and storefronts.',
        ),
      },
    ],
  },

  benefits: [
    {
      title: l('Plus frais l’été', 'Cooler in summer'),
      description: l(
        'Moins de chaleur qui entre par les vitres.',
        'Less heat coming in through the glass.',
      ),
    },
    {
      title: l('Protection UV', 'UV protection'),
      description: l(
        'Aide à protéger planchers et meubles de la décoloration.',
        'Helps protect floors and furniture from fading.',
      ),
    },
    {
      title: l('Intimité', 'Privacy'),
      description: l(
        'Voyez dehors sans être vu.',
        'See out without being seen.',
      ),
    },
    {
      title: l('Look moderne', 'Modern look'),
      description: l(
        'Une façade uniforme et soignée.',
        'A clean, uniform façade.',
      ),
    },
  ],

  process: {
    eyebrow: l('COMMENT ÇA MARCHE', 'HOW IT WORKS'),
    title: l(
      'De la demande à l’installation',
      'From request to installation',
    ),
    items: [
      {
        title: l('Demande en ligne', 'Online request'),
        description: l(
          'Remplissez le formulaire en 2 à 3 minutes, sans compte.',
          'Fill out the form in 2 to 3 minutes, no account needed.',
        ),
      },
      {
        title: l('Évaluation sur place', 'On-site evaluation'),
        description: l(
          'Un installateur mesure vos fenêtres et vous conseille.',
          'An installer measures your windows and advises you.',
        ),
      },
      {
        title: l('Soumission gratuite', 'Free quote'),
        description: l(
          'Consultez le prix détaillé et approuvez-le en ligne.',
          'Review the detailed price and approve it online.',
        ),
      },
      {
        title: l('Installation planifiée', 'Scheduled installation'),
        description: l(
          'Choisissez un rendez-vous et suivez chaque étape.',
          'Pick an appointment and follow each step.',
        ),
      },
    ],
  },

  projects: {
    eyebrow: l('RÉALISATIONS', 'PROJECTS'),
    title: l('Nos derniers projets', 'Our latest projects'),
    description: l(
      'Maisons, commerces et bâtiments : quelques installations récentes.',
      'Homes, shops and buildings: a few recent installations.',
    ),
    all: l('Voir toutes nos réalisations', 'See all our projects'),
    items: [
      {
        image: '/images/townhouse.png',
        caption: l(
          'Résidentiel · Maison de ville',
          'Residential · Townhouse',
        ),
      },
      {
        image: '/images/barber-shop.png',
        caption: l(
          'Commercial · Salon de barbier',
          'Commercial · Barber shop',
        ),
      },
      {
        image: '/images/solar-film.png',
        caption: l(
          'Résidentiel · Porte-patio',
          'Residential · Patio door',
        ),
      },
      {
        image: '/images/window.png',
        caption: l(
          'Résidentiel · Fenêtre',
          'Residential · Window',
        ),
      },
      {
        image: '/images/mirror-film.png',
        caption: l(
          'Commercial · Vitrine',
          'Commercial · Storefront',
        ),
      },
      {
        image: '/images/double-doors.png',
        caption: l(
          'Commercial · Portes doubles',
          'Commercial · Double doors',
        ),
      },
      {
        image: '/images/glass-door.png',
        caption: l(
          'Commercial · Porte vitrée',
          'Commercial · Glass door',
        ),
      },
    ],
  },

  faq: {
    eyebrow: l('QUESTIONS FRÉQUENTES', 'FREQUENTLY ASKED QUESTIONS'),
    title: l('Vous avez des questions ?', 'Have questions?'),
    description: l(
      'Appelez-nous au 514-621-0031 ou écrivez à RS.partners@hotmail.com.',
      'Call us at 514-621-0031 or write to RS.partners@hotmail.com.',
    ),
    items: [
      {
        question: l(
          'La soumission est-elle gratuite ?',
          'Is the quote free?',
        ),
        answer: l(
          'Oui. La soumission est gratuite et personnalisée, préparée après l’évaluation sur place.',
          'Yes. The quote is free and personalized, prepared after the on-site evaluation.',
        ),
      },
      {
        question: l(
          'Vous déplacez-vous à domicile ?',
          'Do you come to my home?',
        ),
        answer: l(
          'Oui. Nous nous déplaçons à Montréal et sur la Rive-Sud.',
          'Yes. We travel across Montréal and the South Shore.',
        ),
      },
      {
        question: l(
          'Pour quels types de projets ?',
          'What types of projects?',
        ),
        answer: l(
          'Maisons, commerces, bureaux, condos et appartements.',
          'Houses, shops, offices, condos and apartments.',
        ),
      },
      {
        question: l(
          'Quelles pellicules installez-vous ?',
          'Which films do you install?',
        ),
        answer: l(
          'Miroir, solaire, anti-UV, intimité, sécurité et décorative. Pas certain ? Nous vous conseillons selon votre objectif.',
          'Mirror, solar, anti-UV, privacy, security and decorative. Not sure? We’ll advise you based on your goal.',
        ),
      },
      {
        question: l(
          'Dois-je créer un compte ?',
          'Do I need an account?',
        ),
        answer: l(
          'Non, pas pour commencer. Un espace client vous permet ensuite de suivre votre projet.',
          'Not to get started. A client account then lets you follow your project.',
        ),
      },
    ],
  },

  cta: {
    title: l(
      'Prêt à transformer vos fenêtres ?',
      'Ready to transform your windows?',
    ),
    description: l(
      'Remplissez notre formulaire en 2 à 3 minutes pour une soumission gratuite, ou appelez-nous au 514-621-0031.',
      'Fill out our 2-to-3-minute form for a free quote, or call us at 514-621-0031.',
    ),
  },

  footer: {
    tagline: l(
      'Montréal • Résidentiel et commercial',
      'Montréal • Residential and commercial',
    ),
    navigation: l('Navigation', 'Navigation'),
    contact: l('Nous joindre', 'Contact us'),
    prototype: l(
      'Prototype de cours • aucune demande réelle envoyée',
      'Course prototype • no real requests sent',
    ),
  },
}

export function useLandingContent() {
  const { locale } = useI18n({ useScope: 'global' })

  function text(value: LocalizedText): string {
    return locale.value.toLowerCase().startsWith('fr')
      ? value.fr
      : value.en
  }

  return {
    content: landing,
    site,
    text,
    locale,
  }
}
